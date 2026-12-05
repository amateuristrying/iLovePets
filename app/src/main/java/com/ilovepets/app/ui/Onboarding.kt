package com.ilovepets.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role as ClickRole
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ilovepets.app.R
import com.ilovepets.app.data.Role
import kotlinx.coroutines.launch

@Composable
internal fun Welcome(onStart: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val artHeight = (maxHeight * .51f).coerceIn(228.dp, 432.dp)
        val logoSize = if (maxWidth < 375.dp) 52 else 62
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Image(painterResource(R.drawable.welcome_art), null,
                Modifier.fillMaxWidth().height(artHeight), contentScale = ContentScale.Fit)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Wordmark(logoSize)
                Spacer(Modifier.height(10.dp))
                Text("Trusted care for your pets,\nwhenever you need it.",
                    textAlign = TextAlign.Center, fontSize = 18.sp, lineHeight = 24.sp)
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                Symbol("paw", Line, Modifier.align(Alignment.TopStart).size(25.dp))
                Column(Modifier.padding(top = 28.dp)) {
                    PrimaryButton("Get Started", onStart, arrow = true)
                }
            }
        }
    }
}

@Composable
internal fun ChooseRole(onRole: (Role) -> Unit, onPlaymates: () -> Unit, onSignIn: () -> Unit) {
    val captions = listOf(
        "Different pets. Same love.\nCare, on your terms.",
        "Find the right fit.\nMeet people who get your pet.",
        "Make the first move.\nConnect when you both say yes.",
    )
    val pager = rememberPagerState { captions.size }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val artHeight = (maxHeight * .43f).coerceIn(184.dp, 365.dp)
        val wide = maxWidth >= 355.dp
        Column(
            Modifier.widthIn(max = 510.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(start = 15.dp, end = 15.dp, top = 12.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            HorizontalPager(state = pager) { page ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painterResource(R.drawable.roles_art), null,
                        Modifier.fillMaxWidth().height(artHeight), contentScale = ContentScale.Fit,
                    )
                    Wordmark(if (wide) 43 else 37)
                    Spacer(Modifier.height(6.dp))
                    Text(captions[page], textAlign = TextAlign.Center, fontSize = 16.sp, lineHeight = 21.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.Center) {
                captions.indices.forEach { index ->
                    Box(
                        Modifier.size(width = 44.dp, height = 42.dp).clip(CircleShape)
                            .clickable { scope.launch { pager.animateScrollToPage(index) } }
                            .semantics { selected = pager.currentPage == index; contentDescription = "Introduction ${index + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(8.dp).background(if (pager.currentPage == index) Blue else Line, CircleShape))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                RoleCard(Role.OWNER, Modifier.weight(1f), onRole)
                RoleCard(Role.CARETAKER, Modifier.weight(1f), onRole)
            }
            TextButton(onClick = onPlaymates) {
                Symbol("paw", Blue, Modifier.size(18.dp))
                Text("Find a playmate for my pet", Modifier.padding(start = 8.dp), fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSignIn) {
                Text("Already have an account? ", color = Quiet, fontSize = 13.sp)
                Text("Sign In", color = Blue, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun RoleCard(role: Role, modifier: Modifier, onRole: (Role) -> Unit) {
    val owner = role == Role.OWNER
    val tint = if (owner) Blue else Yellow
    val shape = RoundedCornerShape(25.dp)
    Column(
        modifier.clip(shape).background(if (owner) SoftBlue else SoftYellow)
            .clickable(role = ClickRole.Button) { onRole(role) }.padding(horizontal = 9.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(42.dp)) {
            Symbol("person", Ink, Modifier.align(Alignment.TopStart).size(34.dp))
            Symbol(if (owner) "heart" else "paw", tint, Modifier.align(Alignment.BottomEnd).size(21.dp))
        }
        Text(
            if (owner) "I’m looking for a pet caretaker" else "I want to become a pet caretaker",
            fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, textAlign = TextAlign.Center,
        )
        Text(
            if (owner) "Find trusted people to care for your pet." else "Share your love for pets and earn.",
            fontSize = 13.sp, lineHeight = 17.sp, color = Quiet, textAlign = TextAlign.Center,
            modifier = Modifier.heightIn(min = 38.dp),
        )
        Box(Modifier.size(35.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
            Symbol("arrow", if (owner) Color.White else Ink, Modifier.size(22.dp))
        }
    }
}
