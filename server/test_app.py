import base64
import io
import json
import sqlite3
import time
import tempfile
import unittest
from pathlib import Path
from uuid import uuid4

from server.app import SCHEMA, create_app, token_digest

PASSWORD = "Maple-loves-park-walks"


class MarketplaceTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.path = Path(self.directory.name) / "pets.sqlite3"
        self.api = create_app(self.path)

    def request(self, method, path, data=None, token=None, expected=200):
        encoded = json.dumps(data).encode() if data is not None else b""
        path, _, query = path.partition("?")
        environ = {
            "REQUEST_METHOD": method, "PATH_INFO": path, "QUERY_STRING": query, "CONTENT_LENGTH": str(len(encoded)),
            "wsgi.input": io.BytesIO(encoded), "REMOTE_ADDR": "test",
        }
        if token:
            environ["HTTP_AUTHORIZATION"] = f"Bearer {token}"
        statuses = []
        raw = b"".join(self.api(environ, lambda status, headers: statuses.append(status)))
        parsed = json.loads(raw)
        self.assertEqual(int(statuses[0].split()[0]), expected, parsed)
        return parsed

    def register(self, name, role, **preferences):
        return self.request("POST", "/register", {
            "name": name, "email": f"{name}@example.com", "password": PASSWORD, "role": role, **preferences,
        }, expected=201)

    def complete(self, account, name, pet="", **preferences):
        return self.request("PUT", "/me", {
            "name": name, "city": "Bengaluru", "pet": pet, "species": ["Dogs"], "bio": "Weekend park walks.",
            **preferences,
        }, account["token"])

    def test_two_users_can_match_and_exchange_messages(self):
        owner = self.register("Isha", "OWNER")
        carer = self.register("Maya", "CARETAKER")
        owner_id, carer_id = (account["profile"]["id"] for account in (owner, carer))
        owner_token, carer_token = (account["token"] for account in (owner, carer))
        self.request("GET", "/discover", token=owner_token, expected=409)
        self.complete(owner, "Isha", "Maple")
        self.assertEqual(self.request("GET", "/discover", token=owner_token)["profiles"], [])
        self.complete(carer, "Maya")
        seen = self.request("GET", "/discover", token=owner_token)["profiles"]
        self.assertEqual([item["id"] for item in seen], [carer_id])
        self.assertNotIn("email", seen[0])

        self.assertIsNone(self.request("POST", "/swipes", {"id": carer_id, "liked": True}, owner_token)["match"])
        owner_thread = f"/matches/{carer_id}/messages"
        carer_thread = f"/matches/{owner_id}/messages"
        self.request("GET", owner_thread, token=owner_token, expected=404)
        self.assertEqual(self.request("POST", "/swipes", {"id": owner_id, "liked": True}, carer_token)["match"]["id"], owner_id)
        self.assertEqual(self.request("GET", "/discover", token=owner_token)["profiles"], [])

        message = {"id": str(uuid4()), "text": "Are you free on Saturday?"}
        sent = self.request("POST", owner_thread, message, owner_token)["messages"]
        self.assertTrue(sent[0]["mine"])
        self.assertEqual(self.request("POST", owner_thread, message, owner_token)["messages"], sent)
        response = self.request("GET", carer_thread, token=carer_token)["messages"]
        self.assertEqual(response[0]["text"], message["text"])
        self.assertFalse(response[0]["mine"])

        outsider = self.register("Zoya", "OWNER")
        self.complete(outsider, "Zoya", "Miso")
        self.request("GET", owner_thread, token=outsider["token"], expected=404)
        self.assertEqual(self.request("GET", "/matches", token=owner_token)["matches"][0]["lastMessage"], message["text"])

    def test_signout_restart_and_signin(self):
        account = self.register("Arun", "OWNER")
        self.complete(account, "Arun", "Pepper")
        self.request("POST", "/signout", {}, token=account["token"])
        self.request("GET", "/me", token=account["token"], expected=401)

        self.api = create_app(self.path)
        self.request("POST", "/signin", {"email": "arun@example.com", "password": "wrong-password"}, expected=401)
        session = self.request("POST", "/signin", {"email": "ARUN@example.com", "password": PASSWORD})
        self.assertEqual(session["profile"]["pet"], "Pepper")
        self.assertNotEqual(session["token"], account["token"])
        self.request("POST", "/register", {
            "name": "Arun", "email": "Arun@example.com", "password": PASSWORD, "role": "OWNER",
        }, expected=409)

    def test_photo_is_saved_and_can_be_removed(self):
        account = self.register("Isha", "OWNER")
        token = account["token"]
        data = {"name": "Isha", "city": "Bengaluru", "pet": "Maple", "species": ["Dogs"], "bio": "Park walks."}
        sample = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi/sample_1.jpg"
        photo = base64.b64encode(sample.read_bytes()).decode()
        self.request("PUT", "/me", data | {"photo": "invalid"}, token, expected=400)
        self.assertEqual(self.request("PUT", "/me", data | {"photo": photo}, token)["photo"], photo)
        self.assertEqual(self.request("GET", "/me", token=token)["photo"], photo)
        self.assertEqual(self.request("PUT", "/me", data | {"photo": ""}, token)["photo"], "")

    def test_passing_excludes_profile_without_creating_match(self):
        owner = self.register("Isha", "OWNER")
        carer = self.register("Maya", "CARETAKER")
        self.complete(owner, "Isha", "Maple")
        self.complete(carer, "Maya")
        self.request("POST", "/swipes", {"id": carer["profile"]["id"], "liked": False}, owner["token"])
        self.request("POST", "/swipes", {"id": owner["profile"]["id"], "liked": True}, carer["token"])
        self.assertEqual(self.request("GET", "/discover", token=owner["token"])["profiles"], [])
        self.assertEqual(self.request("GET", "/matches", token=carer["token"])["matches"], [])

    def test_playmates_are_opt_in_and_match_owner_to_owner(self):
        first = self.register("Isha", "OWNER", playmatesEnabled=True, careEnabled=False)
        second = self.register("Riya", "OWNER")
        third = self.register("Zoya", "OWNER")
        carer = self.register("Maya", "CARETAKER")
        self.complete(first, "Isha", "Maple")
        self.complete(second, "Riya", "Pepper", playmatesEnabled=True)
        self.complete(third, "Zoya", "Miso")
        self.complete(carer, "Maya")

        first_id, second_id, third_id, carer_id = (account["profile"]["id"] for account in (first, second, third, carer))
        first_token, second_token, third_token, carer_token = (account["token"] for account in (first, second, third, carer))
        playmates = "/discover?mode=PLAYMATES"
        self.assertEqual([p["id"] for p in self.request("GET", playmates, token=first_token)["profiles"]], [second_id])
        self.request("GET", playmates, token=third_token, expected=409)
        self.request("GET", playmates, token=carer_token, expected=409)
        self.request("GET", "/discover", token=first_token, expected=409)
        care_profiles = self.request("GET", "/discover", token=carer_token)["profiles"]
        self.assertCountEqual([p["id"] for p in care_profiles], [second_id, third_id])

        playmate_swipe = {"liked": True, "mode": "PLAYMATES"}
        for excluded in (first_id, third_id, carer_id):
            self.request("POST", "/swipes", playmate_swipe | {"id": excluded}, first_token, expected=404)
        self.assertIsNone(self.request("POST", "/swipes", playmate_swipe | {"id": second_id}, first_token)["match"])
        self.assertEqual(self.request("POST", "/swipes", playmate_swipe | {"id": first_id}, second_token)["match"]["id"], first_id)

        messages_path = f"/matches/{second_id}/messages"
        result = self.request("POST", messages_path, {"id": str(uuid4()), "text": "A playdate this weekend?"}, first_token)
        self.assertEqual(result["messages"][0]["text"], "A playdate this weekend?")
        self.complete(first, "Isha", "Maple", playmatesEnabled=False, careEnabled=True)
        self.assertEqual(self.request("GET", messages_path, token=first_token)["messages"], result["messages"])
        self.assertEqual([p["id"] for p in self.request("GET", "/discover", token=first_token)["profiles"]], [carer_id])

    def test_upgrade_preserves_existing_owner_discovery_defaults(self):
        old_path = Path(self.directory.name) / "old.sqlite3"
        uid = str(uuid4())
        token = "existing-session"
        old_schema = "\n".join(line for line in SCHEMA.splitlines()
                               if "playmates INTEGER" not in line and "care INTEGER" not in line)
        with sqlite3.connect(old_path) as old:
            old.executescript(old_schema)
            old.execute("INSERT INTO users (id,email,salt,password,name,role) VALUES (?,?,?,?,?,?)",
                        (uid, "old@example.com", b"", b"", "Lee", "OWNER"))
            old.execute("INSERT INTO sessions VALUES (?,?,?)", (token_digest(token), uid, int(time.time()) + 3600))
        self.api = create_app(old_path)
        current = self.request("GET", "/me", token=token)
        self.assertEqual(current["name"], "Lee")
        self.assertTrue(current["careEnabled"])
        self.assertFalse(current["playmatesEnabled"])

    def test_meetup_lifecycle_is_shared_only_with_the_match(self):
        first = self.register("Riya", "OWNER", playmatesEnabled=True)
        second = self.register("Isha", "OWNER", playmatesEnabled=True)
        stranger = self.register("Zoya", "OWNER", playmatesEnabled=True)
        self.complete(first, "Riya", "Pepper")
        self.complete(second, "Isha", "Maple")
        self.complete(stranger, "Zoya", "Miso")
        first_token, second_token, stranger_token = (account["token"] for account in (first, second, stranger))
        first_id, second_id = (account["profile"]["id"] for account in (first, second))
        meetup_id = str(uuid4())
        draft = {"id": meetup_id, "contactId": second_id, "title": "Saturday playdate", "place": "Cubbon Park",
                 "startsAt": int(time.time() * 1000) + 86_400_000, "note": "Meet at the entrance."}

        self.request("POST", "/meetups", draft, first_token, expected=404)
        for token, contact in ((first_token, second_id), (second_token, first_id)):
            self.request("POST", "/swipes", {"id": contact, "liked": True, "mode": "PLAYMATES"}, token)
        self.request("POST", "/meetups", draft | {"startsAt": 1}, first_token, expected=400)
        proposed = self.request("POST", "/meetups", draft, first_token)
        self.assertEqual(proposed["status"], "PROPOSED")
        self.assertTrue(proposed["proposedByMe"])
        self.assertEqual(proposed["contactName"], "Maple")
        self.assertEqual(self.request("POST", "/meetups", draft, first_token), proposed)
        self.request("POST", "/meetups", draft | {"place": "A different place"}, first_token, expected=409)
        received = self.request("GET", "/meetups", token=second_token)["meetups"]
        self.assertEqual(len(received), 1)
        self.assertEqual(received[0]["contactName"], "Pepper")
        self.assertFalse(received[0]["proposedByMe"])
        self.assertEqual(self.request("GET", "/meetups", token=stranger_token)["meetups"], [])

        path = f"/meetups/{meetup_id}"
        self.request("PUT", path, {"action": "ACCEPT"}, stranger_token, expected=404)
        self.request("PUT", path, {"action": "ACCEPT"}, first_token, expected=409)
        confirmed = self.request("PUT", path, {"action": "ACCEPT"}, second_token)
        self.assertEqual(confirmed["status"], "CONFIRMED")
        self.assertEqual(self.request("PUT", path, {"action": "ACCEPT"}, second_token), confirmed)
        self.request("PUT", path, {"action": "DECLINE"}, second_token, expected=409)
        canceled = self.request("PUT", path, {"action": "CANCEL"}, first_token)
        self.assertEqual(canceled["status"], "CANCELED")
        self.assertEqual(self.request("PUT", path, {"action": "CANCEL"}, first_token), canceled)
        self.request("PUT", path, {"action": "CANCEL"}, second_token, expected=409)

        second_draft = draft | {"id": str(uuid4())}
        self.request("POST", "/meetups", second_draft, first_token)
        declined = self.request("PUT", "/meetups/" + second_draft["id"], {"action": "DECLINE"}, second_token)
        self.assertEqual(declined["status"], "DECLINED")
        self.api = create_app(self.path)
        self.assertCountEqual([p["status"] for p in self.request("GET", "/meetups", token=second_token)["meetups"]],
                              ["CANCELED", "DECLINED"])

    def test_journal_entries_are_private_and_editable(self):
        owner = self.register("Isha", "OWNER")
        other = self.register("Riya", "OWNER")
        carer = self.register("Maya", "CARETAKER")
        self.complete(owner, "Isha", "Maple")
        self.complete(other, "Riya", "Pepper")
        self.complete(carer, "Maya")
        token = owner["token"]
        item = {"id": str(uuid4()), "kind": "WALK", "happenedAt": int(time.time() * 1000), "note": " A park walk. "}
        path = f"/journal/{item['id']}"

        self.request("POST", "/journal", item | {"kind": "NOTE", "note": ""}, token, expected=400)
        self.request("POST", "/journal", item | {"happenedAt": item["happenedAt"] + 600_000}, token, expected=400)
        self.request("POST", "/journal", item, carer["token"], expected=403)
        saved = self.request("POST", "/journal", item, token)
        self.assertEqual(saved["note"], "A park walk.")
        self.assertEqual(self.request("POST", "/journal", item, token), saved)
        self.assertEqual(self.request("GET", "/journal", token=other["token"])["entries"], [])
        self.request("PUT", path, item, other["token"], expected=404)
        self.request("DELETE", path, token=other["token"])
        self.assertEqual(self.request("GET", "/journal", token=token)["entries"], [saved])
        edited = self.request("PUT", path, item | {"kind": "PLAY", "note": "Fetch."}, token)
        self.assertEqual(edited["kind"], "PLAY")
        self.assertEqual(self.request("GET", "/journal", token=token)["entries"], [edited])
        self.request("DELETE", path, token=token)
        self.assertEqual(self.request("GET", "/journal", token=token)["entries"], [])


if __name__ == "__main__":
    unittest.main()
