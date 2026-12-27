package com.uconnect.app.presentation.screens.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uconnect.app.R
import kotlinx.coroutines.launch

private val WelcomeMintBg = Color(0xFFF0FDF4)
private val WelcomeDarkGreen = Color(0xFF0F291E)
private val WelcomePrimaryGreen = Color(0xFF047857)
private val WelcomeMutedGreen = Color(0xFF5B7468)
private val WelcomeCardBorder = Color(0xFFB7D3C4)
private val WelcomeBadgeBg = Color(0xFFD1FAE5)

private data class WelcomeSlide(
    val badge: String,
    val title: String,
    val description: String,
    val isLogo: Boolean,
    val iconRes: Int
)

private val welcomeSlides = listOf(
    WelcomeSlide(
        badge = "UIKA Connection",
        title = "Selamat Datang di U-Connect",
        description = "Platform komunitas resmi mahasiswa Universitas Ibn Khaldun Bogor. Terhubung, berkolaborasi, dan bertumbuh bersama di satu tempat.",
        isLogo = true,
        iconRes = R.drawable.uconnect_logo_mark
    ),
    WelcomeSlide(
        badge = "Kegiatan Kampus",
        title = "Temukan & Ikuti Aktivitas Seru",
        description = "Jelajahi acara kampus dan aktivitas terbuka mahasiswa. Cari berdasarkan kategori, bergabung dalam satu ketukan, dan pantau daftar peserta dengan mudah.",
        isLogo = false,
        iconRes = R.drawable.ic_calendar_month
    ),
    WelcomeSlide(
        badge = "Forum Terverifikasi",
        title = "Diskusi Aman Khusus Mahasiswa",
        description = "Berbagi informasi akademik, tanya jawab, hingga info kampus dalam ruang diskusi terverifikasi — lengkap dengan notifikasi real-time.",
        isLogo = false,
        iconRes = R.drawable.ic_forum
    )
)

@Composable
fun WelcomeOnboardingScreen(
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { welcomeSlides.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == welcomeSlides.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WelcomeMintBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar: brand mark & Lewati
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.uconnect_logo_mark),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = "U-Connect",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WelcomeDarkGreen
                )
            }

            if (!isLastPage) {
                TextButton(onClick = onFinish) {
                    Text(
                        text = "Lewati",
                        color = WelcomeMutedGreen,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(40.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Swipeable slides
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val slide = welcomeSlides[page]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, WelcomeCardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .clip(CircleShape)
                                .background(WelcomeBadgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (slide.isLogo) {
                                Image(
                                    painter = painterResource(id = slide.iconRes),
                                    contentDescription = slide.title,
                                    modifier = Modifier.size(74.dp)
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = slide.iconRes),
                                    contentDescription = slide.title,
                                    tint = WelcomePrimaryGreen,
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = WelcomeBadgeBg
                        ) {
                            Text(
                                text = slide.badge,
                                color = WelcomePrimaryGreen,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = WelcomeDarkGreen,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = slide.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF46534D),
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Animated page dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(welcomeSlides.size) { index ->
                val selected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (selected) 26.dp else 8.dp,
                    label = "dotWidth"
                )
                val color by animateColorAsState(
                    targetValue = if (selected) WelcomePrimaryGreen else WelcomeCardBorder,
                    label = "dotColor"
                )
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Primary action button
        Button(
            onClick = {
                if (isLastPage) {
                    onFinish()
                } else {
                    scope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WelcomePrimaryGreen),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
        ) {
            Text(
                text = if (isLastPage) "Mulai Sekarang" else "Lanjut",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
