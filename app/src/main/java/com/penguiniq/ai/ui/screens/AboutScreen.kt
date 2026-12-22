package com.penguiniq.ai.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.BuildConfig
import com.penguiniq.ai.R
import com.penguiniq.ai.net.OFFICIAL_WEBSITE_URL
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinOutlineButton
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.theme.ButtonShape
import com.penguiniq.ai.ui.theme.PillShape
import com.penguiniq.ai.ui.theme.PenguinIQTheme
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S4
import com.penguiniq.ai.ui.theme.SectionGap
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.S6
import com.penguiniq.ai.ui.theme.ScreenPadding
import com.penguiniq.ai.ui.theme.SmallCardShape
import com.penguiniq.ai.ui.theme.SurfaceShape
import com.penguiniq.ai.ui.theme.ThemePref

/*
 * About — Phase 2 editorial layout.
 *
 * A brand panel introduces the app, then each idea sits in its own quiet card:
 * what it is, why it exists, who built it, social links and open-source rows.
 * The author's preferred bold-italic name treatment and the icon-only social
 * marks are preserved.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val openUrl: (String) -> Unit = { url ->
        runCatching { uriHandler.openUri(url) }
            .onFailure {
                Toast.makeText(context, R.string.pg_link_open_failed, Toast.LENGTH_SHORT).show()
            }
    }

    Column(
        modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        PenguinTopBar(
            onMenuClick = onBack,
            leftIcon = PenguinIcons.Back,
            leftContentDescription = stringResource(R.string.pg_msg_back),
            center = TopBarCenter.TITLE,
            title = stringResource(R.string.pg_about_title),
            showSettings = false,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = AboutMaxWidthDp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = S5),
                verticalArrangement = Arrangement.spacedBy(SectionGap),
            ) {
                item { AboutIdentity() }
                item { AboutIntro() }
                item {
                    AboutSection(
                        title = stringResource(R.string.pg_about_why_heading),
                        body = stringResource(R.string.pg_about_why_body),
                        icon = PenguinIcons.Sparkle,
                    )
                }
                item { AboutAuthor() }
                item { AboutConnect(onOpenUrl = openUrl) }
                item { AboutOpenSource(onOpenUrl = openUrl) }
                item { AboutFooter() }
            }
        }
    }
}

private val AboutMaxWidthDp = 640.dp
private val BrandIconSize = 24.dp
private val BrandTouchTarget = 52.dp

/**
 * About identity logo frame radius, concentric with the badge artwork.
 * `penguin_logo_badge.png` is a 1024px rounded square whose plate corner
 * measures ~175px (~16.4dp at the 96dp shown size). The 112dp frame sits
 * ~9.6dp outside the plate on every side (8dp half-size delta + ~1.6dp
 * artwork inset), so the concentric outer radius is 16.4 + 9.6 = 26dp.
 * Matching the fraction instead would pinch the gap at the corners.
 */
private val AppLogoFrameRadius = 26.dp

@Composable
private fun AboutIdentity() {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = S5, vertical = S6),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(AppLogoFrameRadius),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(112.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.penguin_logo_badge),
                        contentDescription = null,
                        modifier = Modifier.size(96.dp),
                    )
                }
            }
            Spacer(Modifier.height(S4))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(S2))
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = stringResource(R.string.pg_about_version_line, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun AboutIntro() {
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(S3),
            modifier = Modifier.padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.pg_about_what_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.pg_about_not_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutSection(
    title: String,
    body: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(S3),
            modifier = Modifier.padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(S2))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AboutAuthor() {
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.pg_about_who_heading),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.pg_about_who_name),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.pg_about_who_role),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutConnect(onOpenUrl: (String) -> Unit) {
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(S4),
            modifier = Modifier.padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.pg_about_connect_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(S3, Alignment.CenterHorizontally),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SocialBadge(
                    iconRes = R.drawable.ic_whatsapp,
                    label = stringResource(R.string.pg_about_whatsapp),
                    url = AboutLinks.whatsapp,
                    onOpen = onOpenUrl,
                )
                SocialBadge(
                    iconRes = R.drawable.ic_instagram,
                    label = stringResource(R.string.pg_about_instagram),
                    url = AboutLinks.instagram,
                    onOpen = onOpenUrl,
                )
                SocialBadge(
                    iconRes = R.drawable.ic_github,
                    label = stringResource(R.string.pg_about_github),
                    url = AboutLinks.github,
                    onOpen = onOpenUrl,
                )
                SocialBadge(
                    iconRes = R.drawable.ic_linkedin,
                    label = stringResource(R.string.pg_about_linkedin),
                    url = AboutLinks.linkedin,
                    onOpen = onOpenUrl,
                )
            }
        }
    }
}

@Composable
private fun SocialBadge(
    iconRes: Int,
    label: String,
    url: String?,
    onOpen: (String) -> Unit,
) {
    val gesture = if (url != null) {
        Modifier.clickable(role = Role.Button) { onOpen(url) }
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clip(CircleShape)
            .then(gesture),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.size(BrandTouchTarget),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(BrandIconSize),
                )
            }
        }
    }
}

@Composable
private fun AboutOpenSource(onOpenUrl: (String) -> Unit) {
    Surface(
        shape = SurfaceShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(S3),
            modifier = Modifier.padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.pg_about_repo_heading),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.pg_about_repo_line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AboutLinkRow(
                iconRes = R.drawable.ic_github,
                label = stringResource(R.string.pg_about_view_repo),
                onClick = { onOpenUrl(AboutLinks.repository) },
            )
            AboutLinks.website?.let { url ->
                PenguinOutlineButton(
                    text = stringResource(R.string.pg_about_website),
                    onClick = { onOpenUrl(url) },
                    leadingIcon = PenguinIcons.MenuBook,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun AboutLinkRow(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = ButtonShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BrandTouchTarget),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(S2))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = PenguinIcons.ArrowFwd,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AboutFooter() {
    Column(verticalArrangement = Arrangement.spacedBy(S3)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.pg_about_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal object AboutLinks {
    const val repository: String = "https://github.com/theSimpleCoder37/PenguinIQAI"
    val website: String? = OFFICIAL_WEBSITE_URL.ifBlank { null }
    val whatsapp: String? = "https://chat.whatsapp.com/D6hEVt2S6wOF2p5bdUp7Q3"
    val instagram: String? = "https://www.instagram.com/walkwithrehan"
    val github: String? = "https://github.com/theSimpleCoder37"
    val linkedin: String? = "https://www.linkedin.com/in/rehan-sayyed1102"
}
