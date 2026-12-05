"""SQLite-backed iLovePets API. Run with Python for development or serve application via WSGI."""

import base64
import binascii
import hashlib
import hmac
import json
import os
import re
import secrets
import sqlite3
import time
from contextlib import closing
from http import HTTPStatus
from pathlib import Path
from urllib.parse import parse_qs
from uuid import UUID, uuid4

ROLES = {"OWNER", "CARETAKER"}
JOURNAL_KINDS = {"WALK", "MEAL", "PLAY", "GROOMING", "NOTE"}
SPECIES = {"Dogs", "Cats", "Birds", "Fish", "Small pets"}
EMAIL = re.compile(r"[^\s@]+@[^\s@]+\.[^\s@]+")
SESSION_SECONDS = 30 * 24 * 60 * 60
SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    email TEXT NOT NULL UNIQUE,
    salt BLOB NOT NULL,
    password BLOB NOT NULL,
    name TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('OWNER', 'CARETAKER')),
    city TEXT NOT NULL DEFAULT '',
    pet TEXT NOT NULL DEFAULT '',
    species TEXT NOT NULL DEFAULT '[]',
    bio TEXT NOT NULL DEFAULT '',
    photo TEXT NOT NULL DEFAULT '',
    playmates INTEGER NOT NULL DEFAULT 0 CHECK (playmates IN (0, 1)),
    care INTEGER NOT NULL DEFAULT 1 CHECK (care IN (0, 1)),
    complete INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS sessions (
    digest TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS session_expiry ON sessions(expires);
CREATE TABLE IF NOT EXISTS auth_attempts (address TEXT NOT NULL, at INTEGER NOT NULL);
CREATE INDEX IF NOT EXISTS attempts_by_address ON auth_attempts(address, at);
CREATE INDEX IF NOT EXISTS attempts_by_date ON auth_attempts(at);
CREATE INDEX IF NOT EXISTS discover_by_role ON users(role, complete, id);
CREATE TABLE IF NOT EXISTS swipes (
    actor TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    liked INTEGER NOT NULL,
    PRIMARY KEY (actor, target)
);
CREATE INDEX IF NOT EXISTS swipe_reverse ON swipes(target, actor);
CREATE TABLE IF NOT EXISTS messages (
    sender TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    recipient TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    id TEXT NOT NULL,
    body TEXT NOT NULL,
    sent_at INTEGER NOT NULL,
    PRIMARY KEY (sender, id)
);
CREATE INDEX IF NOT EXISTS message_thread ON messages(sender, recipient, sent_at DESC);
CREATE TABLE IF NOT EXISTS meetups (
    id TEXT PRIMARY KEY,
    proposer TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    contact TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    place TEXT NOT NULL,
    starts_at INTEGER NOT NULL,
    note TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PROPOSED', 'CONFIRMED', 'DECLINED', 'CANCELED')),
    canceled_by TEXT REFERENCES users(id) ON DELETE SET NULL,
    CHECK (proposer != contact)
);
CREATE INDEX IF NOT EXISTS meetup_proposer ON meetups(proposer, starts_at);
CREATE INDEX IF NOT EXISTS meetup_contact ON meetups(contact, starts_at);
CREATE TABLE IF NOT EXISTS journal (
    owner TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    id TEXT NOT NULL,
    kind TEXT NOT NULL CHECK (kind IN ('WALK', 'MEAL', 'PLAY', 'GROOMING', 'NOTE')),
    happened_at INTEGER NOT NULL,
    note TEXT NOT NULL,
    PRIMARY KEY (owner, id)
);
CREATE INDEX IF NOT EXISTS journal_history ON journal(owner, happened_at DESC);
"""


class ApiError(Exception):
    def __init__(self, status, message):
        super().__init__(message)
        self.status = HTTPStatus(status)


def connect(path):
    db = sqlite3.connect(path, timeout=5)
    db.row_factory = sqlite3.Row
    db.execute("PRAGMA foreign_keys = ON")
    return db


def initialize(path):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with closing(connect(path)) as db:
        db.execute("PRAGMA journal_mode = WAL")
        db.executescript(SCHEMA)
        with db:
            db.execute("BEGIN IMMEDIATE")
            columns = {row["name"] for row in db.execute("PRAGMA table_info(users)")}
            if "photo" not in columns:
                db.execute("ALTER TABLE users ADD COLUMN photo TEXT NOT NULL DEFAULT ''")
            if "playmates" not in columns:
                db.execute("ALTER TABLE users ADD COLUMN playmates INTEGER NOT NULL DEFAULT 0 CHECK (playmates IN (0, 1))")
            if "care" not in columns:
                db.execute("ALTER TABLE users ADD COLUMN care INTEGER NOT NULL DEFAULT 1 CHECK (care IN (0, 1))")


def password_key(password, salt):
    return hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 600_000, dklen=32)


def token_digest(token):
    return hashlib.sha256(token.encode()).hexdigest()


def profile(row):
    return {
        "id": row["id"], "name": row["name"], "role": row["role"], "city": row["city"],
        "pet": row["pet"], "species": json.loads(row["species"]), "bio": row["bio"], "photo": row["photo"],
        "playmatesEnabled": bool(row["playmates"]), "careEnabled": bool(row["care"]),
    }


def field(data, key, maximum, minimum=1):
    value = data.get(key)
    if not isinstance(value, str) or not minimum <= len(value.strip()) <= maximum or "\x00" in value:
        raise ApiError(400, f"Enter a valid {key}.")
    return value.strip()


def body(environ):
    try:
        length = int(environ.get("CONTENT_LENGTH") or 0)
    except ValueError:
        raise ApiError(400, "Invalid request.") from None
    if not 0 < length <= (105_000 if environ["PATH_INFO"] == "/me" else 12_000):
        raise ApiError(400, "Invalid request size.")
    try:
        data = json.loads(environ["wsgi.input"].read(length))
    except (UnicodeError, ValueError, RecursionError):
        raise ApiError(400, "Invalid JSON.") from None
    if not isinstance(data, dict):
        raise ApiError(400, "Expected a JSON object.")
    return data


def authorize(db, environ):
    auth = environ.get("HTTP_AUTHORIZATION", "")
    if auth.startswith("Bearer ") and len(auth) <= 128:
        digest = token_digest(auth[7:])
        user = db.execute(
            "SELECT u.* FROM users u JOIN sessions s ON s.user_id = u.id WHERE s.digest = ? AND s.expires > ?",
            (digest, int(time.time())),
        ).fetchone()
        if user:
            return user, digest
    raise ApiError(401, "Your session expired. Sign in again.")


def authenticate(db, environ, register):
    data = body(environ)
    email = field(data, "email", 254).lower()
    password = data.get("password")
    if not EMAIL.fullmatch(email):
        raise ApiError(400, "Enter a valid email address.")
    if not isinstance(password, str) or not 12 <= len(password) <= 128:
        raise ApiError(400, "Use 12 to 128 characters for your password.")
    now = int(time.time())
    address = environ.get("REMOTE_ADDR", "unknown")
    with db:
        db.execute("DELETE FROM auth_attempts WHERE at < ?", (now - 600,))
        attempts = db.execute("SELECT COUNT(*) FROM auth_attempts WHERE address = ?", (address,)).fetchone()[0]
        if attempts >= 25:
            raise ApiError(429, "Too many attempts. Try again in a few minutes.")
        db.execute("INSERT INTO auth_attempts VALUES (?, ?)", (address, now))
    if register:
        name = field(data, "name", 60, 2)
        role = data.get("role")
        if not isinstance(role, str) or role not in ROLES:
            raise ApiError(400, "Choose a pet owner or caretaker account.")
        playmates, care = discovery_preferences(data, role, playmates=False, care=True)
        salt = secrets.token_bytes(16)
        user_id = str(uuid4())
        key = password_key(password, salt)
        try:
            with db:
                db.execute("INSERT INTO users (id,email,salt,password,name,role,playmates,care) VALUES (?,?,?,?,?,?,?,?)",
                           (user_id, email, salt, key, name, role, playmates, care))
        except sqlite3.IntegrityError:
            raise ApiError(409, "An account already exists for this email.") from None
        user = db.execute("SELECT * FROM users WHERE id = ?", (user_id,)).fetchone()
    else:
        user = db.execute("SELECT * FROM users WHERE email = ?", (email,)).fetchone()
        key = password_key(password, user["salt"] if user else b"\0" * 16)
        if not user or not hmac.compare_digest(user["password"], key):
            raise ApiError(401, "Email or password is incorrect.")
    token = secrets.token_urlsafe(32)
    with db:
        db.execute("DELETE FROM sessions WHERE expires <= ?", (now,))
        db.execute("INSERT INTO sessions VALUES (?, ?, ?)", (token_digest(token), user["id"], now + SESSION_SECONDS))
    return {"token": token, "profile": profile(user)}


def discovery_preferences(data, role, playmates, care):
    playmates = data.get("playmatesEnabled", playmates)
    care = data.get("careEnabled", care)
    if not isinstance(playmates, bool) or not isinstance(care, bool):
        raise ApiError(400, "Choose where your pet can be discovered.")
    if role == "CARETAKER" and (playmates or not care):
        raise ApiError(400, "Caretaker profiles participate in Care.")
    return playmates, care


def save_profile(db, user, data):
    name = field(data, "name", 60, 2)
    city = field(data, "city", 60)
    pet = field(data, "pet", 60) if user["role"] == "OWNER" else ""
    bio = field(data, "bio", 600)
    species = data.get("species")
    if not isinstance(species, list) or not 1 <= len(species) <= len(SPECIES) or any(
        not isinstance(item, str) or item not in SPECIES for item in species
    ):
        raise ApiError(400, "Choose the types of pets for your profile.")
    photo = data.get("photo", user["photo"])
    if not isinstance(photo, str) or len(photo) > 96_000:
        raise ApiError(400, "Choose a smaller profile photo.")
    if photo:
        try:
            jpeg = base64.b64decode(photo, validate=True)
        except (binascii.Error, ValueError):
            raise ApiError(400, "Invalid profile photo.") from None
        if not (jpeg.startswith(b"\xff\xd8\xff") and jpeg.endswith(b"\xff\xd9")):
            raise ApiError(400, "Use a JPEG profile photo.")
    with db:
        db.execute("BEGIN IMMEDIATE")
        current = db.execute("SELECT playmates, care FROM users WHERE id=?", (user["id"],)).fetchone()
        playmates, care = discovery_preferences(data, user["role"], bool(current["playmates"]), bool(current["care"]))
        db.execute("UPDATE users SET name=?, city=?, pet=?, species=?, bio=?, photo=?, playmates=?, care=?, complete=1 WHERE id=?",
                   (name, city, pet, json.dumps(sorted(set(species))), bio, photo, playmates, care, user["id"]))
    return profile(db.execute("SELECT * FROM users WHERE id = ?", (user["id"],)).fetchone())


def target_role(user, mode):
    if mode == "CARE":
        if not user["care"]:
            raise ApiError(409, "Enable Care to continue.")
        return "CARETAKER" if user["role"] == "OWNER" else "OWNER"
    if mode == "PLAYMATES":
        if user["role"] != "OWNER" or not user["playmates"]:
            raise ApiError(409, "Enable Playmates on a pet owner profile to continue.")
        return "OWNER"
    raise ApiError(400, "Choose Care or Playmates.")


def discover(db, user, mode):
    role = target_role(user, mode)
    rows = db.execute("""
        SELECT u.* FROM users u
        WHERE u.role = :role AND u.complete = 1 AND u.id != :uid
          AND CASE WHEN :playmates = 1 THEN u.playmates ELSE u.care END = 1
          AND NOT EXISTS (SELECT 1 FROM swipes s WHERE s.actor = :uid AND s.target = u.id)
        ORDER BY u.city = :city COLLATE NOCASE DESC, u.id LIMIT 24
    """, {"role": role, "uid": user["id"], "city": user["city"], "playmates": mode == "PLAYMATES"})
    return {"profiles": [profile(row) for row in rows]}


def swipe(db, user, data):
    target_id = field(data, "id", 36)
    liked = data.get("liked")
    if not isinstance(liked, bool):
        raise ApiError(400, "Choose whether you are interested.")
    mode = data.get("mode", "CARE")
    with db:
        db.execute("BEGIN IMMEDIATE")
        # Re-read both profiles inside the write transaction so an opt-out takes effect atomically.
        user = db.execute("SELECT * FROM users WHERE id = ?", (user["id"],)).fetchone()
        role = target_role(user, mode)
        target = db.execute("""
            SELECT * FROM users
            WHERE id = ? AND id != ? AND complete = 1 AND role = ?
              AND CASE WHEN ? = 1 THEN playmates ELSE care END = 1
        """, (target_id, user["id"], role, mode == "PLAYMATES")).fetchone()
        if not target:
            raise ApiError(404, "This profile is unavailable.")
        db.execute("INSERT INTO swipes VALUES (?, ?, ?) ON CONFLICT DO NOTHING", (user["id"], target_id, liked))
        return {"match": profile(target) if is_match(db, user["id"], target_id) else None}


def is_match(db, user_id, other_id):
    return db.execute("""
        SELECT 1 FROM swipes a JOIN swipes b ON b.actor=a.target AND b.target=a.actor
        WHERE a.actor=? AND a.target=? AND a.liked=1 AND b.liked=1
    """, (user_id, other_id)).fetchone() is not None


def connections(db, user):
    uid = user["id"]
    rows = db.execute("""
        SELECT u.*, (
            SELECT body FROM messages m
            WHERE (m.sender = :uid AND m.recipient = u.id) OR (m.sender = u.id AND m.recipient = :uid)
            ORDER BY m.sent_at DESC, m.rowid DESC LIMIT 1
        ) AS last_message
        FROM swipes a JOIN swipes b ON b.actor = a.target AND b.target = a.actor
        JOIN users u ON u.id = b.actor
        WHERE a.actor = :uid AND a.liked = 1 AND b.liked = 1 ORDER BY u.name COLLATE NOCASE, u.id
    """, {"uid": uid})
    return {"matches": [{"profile": profile(row), "lastMessage": row["last_message"] or ""} for row in rows]}


def conversation(db, user, other, data=None):
    uid = user["id"]
    if not is_match(db, uid, other):
        raise ApiError(404, "This conversation is unavailable.")
    if data is not None:
        text = field(data, "text", 1000)
        try:
            message_id = str(UUID(field(data, "id", 36)))
        except ValueError:
            raise ApiError(400, "Invalid message ID.") from None
        with db:
            db.execute(
                "INSERT INTO messages VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING",
                (uid, other, message_id, text, time.time_ns() // 1_000_000),
            )
            previous = db.execute(
                "SELECT recipient, body FROM messages WHERE sender = ? AND id = ?", (uid, message_id),
            ).fetchone()
            if previous["recipient"] != other or previous["body"] != text:
                raise ApiError(409, "This message ID is already in use.")
    rows = db.execute("""
        SELECT * FROM messages
        WHERE (sender=? AND recipient=?) OR (sender=? AND recipient=?)
        ORDER BY sent_at DESC, rowid DESC LIMIT 200
    """, (uid, other, other, uid)).fetchall()
    return {"messages": [
        {"id": f'{row["sender"]}:{row["id"]}', "text": row["body"],
         "mine": row["sender"] == uid, "sentAt": row["sent_at"]} for row in reversed(rows)
    ]}


def uuid_field(data, key):
    try:
        return str(UUID(field(data, key, 36, 36)))
    except ValueError:
        raise ApiError(400, "Invalid identifier.") from None


def optional_note(data, maximum):
    return field({"note": data.get("note", "")}, "note", maximum, minimum=0)


def meetup_rows(db, uid, meetup_id=None):
    return db.execute("""
        SELECT m.*, CASE WHEN m.proposer = :uid THEN m.contact ELSE m.proposer END AS contact_id,
               COALESCE(NULLIF(u.pet, ''), u.name) AS contact_name
        FROM meetups m
        JOIN users u ON u.id = CASE WHEN m.proposer = :uid THEN m.contact ELSE m.proposer END
        WHERE (m.proposer = :uid OR m.contact = :uid) AND (:id IS NULL OR m.id = :id)
        ORDER BY m.starts_at, m.id
    """, {"uid": uid, "id": meetup_id})


def meetup_payload(row, uid):
    return {
        "id": row["id"], "contactId": row["contact_id"], "contactName": row["contact_name"],
        "title": row["title"], "place": row["place"], "startsAt": row["starts_at"], "note": row["note"],
        "status": row["status"], "proposedByMe": row["proposer"] == uid,
    }


def propose_meetup(db, uid, data):
    meetup_id = uuid_field(data, "id")
    contact_id = uuid_field(data, "contactId")
    title, place = field(data, "title", 60, 2), field(data, "place", 120, 2)
    starts_at, note = data.get("startsAt"), optional_note(data, 400)
    if type(starts_at) is not int:
        raise ApiError(400, "Choose a meetup date and time.")
    with db:
        db.execute("BEGIN IMMEDIATE")
        existing = db.execute("SELECT * FROM meetups WHERE id = ?", (meetup_id,)).fetchone()
        if existing:
            actual = tuple(existing[key] for key in ("proposer", "contact", "title", "place", "starts_at", "note"))
            if actual != (uid, contact_id, title, place, starts_at, note):
                raise ApiError(409, "This meetup has changed. Try again.")
        else:
            now = time.time_ns() // 1_000_000
            if not now < starts_at <= now + 365 * 24 * 60 * 60 * 1000:
                raise ApiError(400, "Choose a future date within the next year.")
            if not is_match(db, uid, contact_id):
                raise ApiError(404, "Choose one of your matches.")
            db.execute("INSERT INTO meetups (id, proposer, contact, title, place, starts_at, note, status) "
                       "VALUES (?, ?, ?, ?, ?, ?, ?, 'PROPOSED')",
                       (meetup_id, uid, contact_id, title, place, starts_at, note))
        return meetup_payload(meetup_rows(db, uid, meetup_id).fetchone(), uid)


def respond_to_meetup(db, uid, meetup_id, action):
    if action not in ("ACCEPT", "DECLINE", "CANCEL"):
        raise ApiError(400, "Choose a meetup response.")
    with db:
        db.execute("BEGIN IMMEDIATE")
        row = meetup_rows(db, uid, meetup_id).fetchone()
        if not row:
            raise ApiError(404, "This meetup is unavailable.")
        status, mine = row["status"], row["proposer"] == uid
        updated = {"ACCEPT": "CONFIRMED", "DECLINE": "DECLINED", "CANCEL": "CANCELED"}[action]
        if action in ("ACCEPT", "DECLINE"):
            allowed = not mine and status == "PROPOSED"
            retry = not mine and status == updated
        else:
            allowed = (mine and status == "PROPOSED") or status == "CONFIRMED"
            retry = status == updated and row["canceled_by"] == uid
        if retry:
            return meetup_payload(row, uid)
        if not allowed or row["starts_at"] <= time.time_ns() // 1_000_000:
            raise ApiError(409, "This meetup has changed. Refresh to see its current status.")
        db.execute("UPDATE meetups SET status=?, canceled_by=? WHERE id=?",
                   (updated, uid if action == "CANCEL" else None, meetup_id))
        return meetup_payload(meetup_rows(db, uid, meetup_id).fetchone(), uid)


def journal_payload(row):
    return {"id": row["id"], "kind": row["kind"], "happenedAt": row["happened_at"], "note": row["note"]}


def save_journal_entry(db, uid, data, entry_id=None):
    kind, happened_at, note = data.get("kind"), data.get("happenedAt"), optional_note(data, 600)
    if not isinstance(kind, str) or kind not in JOURNAL_KINDS:
        raise ApiError(400, "Choose an activity type.")
    if type(happened_at) is not int or not 0 < happened_at <= time.time_ns() // 1_000_000 + 300_000:
        raise ApiError(400, "Choose a date and time that has passed.")
    if kind == "NOTE" and not note:
        raise ApiError(400, "Write a note.")
    editing = entry_id is not None
    entry_id = entry_id or uuid_field(data, "id")
    values = (kind, happened_at, note)
    with db:
        db.execute("BEGIN IMMEDIATE")
        current = db.execute("SELECT kind, happened_at, note FROM journal WHERE owner=? AND id=?", (uid, entry_id)).fetchone()
        if editing:
            if not current:
                raise ApiError(404, "This journal entry is unavailable.")
            db.execute("UPDATE journal SET kind=?, happened_at=?, note=? WHERE owner=? AND id=?", (*values, uid, entry_id))
        elif current:
            if tuple(current) != values:
                raise ApiError(409, "This journal entry has changed. Try again.")
        else:
            db.execute("INSERT INTO journal VALUES (?, ?, ?, ?, ?)", (uid, entry_id, *values))
    return {"id": entry_id, "kind": kind, "happenedAt": happened_at, "note": note}


def dispatch(db, environ):
    method, path = environ["REQUEST_METHOD"], environ["PATH_INFO"]
    route = (method, path)
    if route == ("GET", "/health"):
        return 200, {"status": "ok"}
    if route in (("POST", "/register"), ("POST", "/signin")):
        return (201 if path == "/register" else 200), authenticate(db, environ, path == "/register")

    user, digest = authorize(db, environ)
    if route == ("GET", "/me"):
        return 200, profile(user)
    if route == ("PUT", "/me"):
        return 200, save_profile(db, user, body(environ))
    if route == ("POST", "/signout"):
        with db:
            db.execute("DELETE FROM sessions WHERE digest = ?", (digest,))
        return 200, {}
    if not user["complete"]:
        raise ApiError(409, "Finish setting up your profile.")
    if route == ("GET", "/discover"):
        params = parse_qs(environ.get("QUERY_STRING", ""), keep_blank_values=True)
        return 200, discover(db, user, params.get("mode", ["CARE"])[0])
    if route == ("POST", "/swipes"):
        return 200, swipe(db, user, body(environ))
    if route == ("GET", "/matches"):
        return 200, connections(db, user)
    uid = user["id"]
    if route == ("GET", "/meetups"):
        return 200, {"meetups": [meetup_payload(row, uid) for row in meetup_rows(db, uid)]}
    if route == ("POST", "/meetups"):
        return 200, propose_meetup(db, uid, body(environ))
    meetup = re.fullmatch(r"/meetups/([0-9a-f-]{36})", path)
    if meetup and method == "PUT":
        return 200, respond_to_meetup(db, uid, meetup[1], body(environ).get("action"))
    journal = re.fullmatch(r"/journal(?:/([0-9a-f-]{36}))?", path)
    if journal:
        if user["role"] != "OWNER":
            raise ApiError(403, "The pet journal belongs to a pet owner profile.")
        entry_id = journal[1]
        if method == "GET" and entry_id is None:
            rows = db.execute("SELECT * FROM journal WHERE owner=? ORDER BY happened_at DESC, id", (uid,))
            return 200, {"entries": [journal_payload(row) for row in rows]}
        if (method == "POST" and entry_id is None) or (method == "PUT" and entry_id is not None):
            return 200, save_journal_entry(db, uid, body(environ), entry_id)
        if method == "DELETE" and entry_id is not None:
            with db:
                db.execute("DELETE FROM journal WHERE owner=? AND id=?", (uid, entry_id))
            return 200, {}
    thread = re.fullmatch(r"/matches/([0-9a-f-]{36})/messages", path)
    if thread and method in {"GET", "POST"}:
        return 200, conversation(db, user, thread[1], body(environ) if method == "POST" else None)
    raise ApiError(404, "Page not found.")


def create_app(db_path):
    initialize(db_path)

    def handle(environ, start_response):
        try:
            with closing(connect(db_path)) as db:
                status, payload = dispatch(db, environ)
        except ApiError as exc:
            status, payload = exc.status, {"error": str(exc)}
        raw = json.dumps(payload, ensure_ascii=False).encode()
        start_response(f"{int(status)} {HTTPStatus(status).phrase}", [
            ("Content-Type", "application/json; charset=utf-8"),
            ("Content-Length", str(len(raw))),
            ("Cache-Control", "no-store"),
        ])
        return [raw]

    return handle


def application(environ, start_response):
    """WSGI entry point. Initialize the database once before starting workers."""
    app = application.handler
    if app is None:
        app = create_app(os.environ["PETS_DB"])
        application.handler = app
    return app(environ, start_response)


application.handler = None


if __name__ == "__main__":
    from wsgiref.simple_server import make_server

    db_path = os.environ.get("PETS_DB", "server/pets.sqlite3")
    with make_server("127.0.0.1", int(os.environ.get("PETS_PORT", "8080")), create_app(db_path)) as server:
        print("iLovePets API listening on loopback.", flush=True)
        server.serve_forever()
