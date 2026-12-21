package com.penguiniq.ai.ui.screens

import android.widget.Toast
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.penguiniq.ai.BuildConfig
import com.penguiniq.ai.R
import com.penguiniq.ai.net.OFFICIAL_WEBSITE_URL
import com.penguiniq.ai.ui.components.PenguinIcons
import com.penguiniq.ai.ui.components.PenguinTopBar
import com.penguiniq.ai.ui.components.TopBarCenter
import com.penguiniq.ai.ui.theme.S2
import com.penguiniq.ai.ui.theme.S3
import com.penguiniq.ai.ui.theme.S5
import com.penguiniq.ai.ui.theme.S6

/*
 * About — identity, the reason the app exists, and the one place a student can
 * reach the developer outside the app. Route, not a sheet: the page scrolls and
 * TalkBack can group its sections.
 *
 * The four social marks are official Font Awesome Free brand icons rendered as
 * VectorDrawables (res/drawable/ic_whatsapp.xml, ic_instagram.xml, ic_github.xml,
 * ic_linkedin.xml). Geometry is copied from the upstream SVGs — nothing redrawn.
 * Each renders at a fixed 24 dp inside a 48 dp touch target; the vector itself
 * is a square 512 viewport so the brand mark keeps its true proportions.
 *
 * Destinations live in [AboutLinks] (shared with the Help community section). All four are owner-supplied and live; a
 * future null entry still renders as a plain brand icon instead of a dead link,
 * so the design degrades safely if a destination is ever removed.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    // A phone with no browser/intent handler must not look like a dead tap.
    // openUri throws only in that (rare) case; show one short system toast.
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
                contentPadding = PaddingValues(horizontal = S5, vertical = S5),
                verticalArrangement = Arrangement.spacedBy(S5),
            ) {
                item { AboutIdentity() }
                item { AboutIntro() }
                item {
                    AboutSection(
                        title = stringResource(R.string.pg_about_why_heading),
                        body = stringResource(R.string.pg_about_why_body),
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

/** Keeps the prose readable on tablets instead of stretching to 1000 dp. */
private val AboutMaxWidthDp = 640.dp

/** Fixed 24 dp glyph size for every brand mark (owner spec). */
private val BrandIconSize = 24.dp

/** 48 dp minimum touch target that wraps the 24 dp glyph. */
private val BrandTouchTarget = 48.dp

@Composable
private fun AboutIdentity() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.penguin_logo_badge),
            contentDescription = null,
            modifier = Modifier.size(96.dp),
        )
        Spacer(Modifier.height(S2))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.pg_about_version_line, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AboutIntro() {
    Column(verticalArrangement = Arrangement.spacedBy(S2)) {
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

@Composable
private fun AboutSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(S2)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AboutAuthor() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.pg_about_who_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        // Owner device QA: the name carries emphasis (bold + italic) so the
        // identity line reads deliberate, and the role follows the owner's
        // exact convention "Developer · Computer Science Student".
        Text(
            text = stringResource(R.string.pg_about_who_name),
            style = MaterialTheme.typography.bodyLarge.copy(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutConnect(onOpenUrl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(S3)) {
        Text(
            text = stringResource(R.string.pg_about_connect_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        // Owner device QA: captioned badges read cluttered. Icon-only badges,
        // centred; FlowRow stays as the narrow-screen wrap guard.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(S5, Alignment.CenterHorizontally),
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

/**
 * One brand mark: 24 dp glyph centred in a 48 dp touch target.
 *
 * Owner device QA: labels removed — the marks are recognizable on their own,
 * and the row reads cleaner without captions. [label] now lives only in the
 * merged semantics, so TalkBack still announces the platform name once.
 */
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
            // mergeDescendants: TalkBack reads the platform name once.
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clip(CircleShape)
            .then(gesture),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.size(BrandTouchTarget),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    // The name is carried by the merged semantics above; a second
                    // description here would be announced twice.
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BrandIconSize),
                )
            }
        }
    }
}

@Composable
private fun AboutOpenSource(onOpenUrl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(S2)) {
        Text(
            text = stringResource(R.string.pg_about_repo_heading),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.pg_about_repo_line),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BrandTouchTarget)
                .clip(RoundedCornerShape(S3))
                .clickable(role = Role.Button) { onOpenUrl(AboutLinks.repository) }
                .padding(vertical = S2),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(S2))
            Text(
                text = stringResource(R.string.pg_about_view_repo),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        AboutLinks.website?.let { url ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = BrandTouchTarget)
                    .clip(RoundedCornerShape(S3))
                    .clickable(role = Role.Button) { onOpenUrl(url) }
                    .padding(vertical = S2),
            ) {
                Icon(
                    imageVector = PenguinIcons.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(S2))
                Text(
                    text = stringResource(R.string.pg_about_website),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AboutFooter() {
    Column(verticalArrangement = Arrangement.spacedBy(S3)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            // Owner request: the separate icon-credit block is gone. The CC BY 4.0
            // attribution for the Font Awesome brand icons lives inside this one
            // quiet footer line instead — legally required, visually minimal.
            text = stringResource(R.string.pg_about_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Social destinations supplied by the owner. Filling one in here turns that
 * badge into a button — no other code changes. A null value deliberately
 * renders a non-clickable brand mark so no dead link can ship.
 *
 * [repository] is private today and will be made public after release; the row
 * intentionally stays live because the owner controls when that happens.
 */
internal object AboutLinks {
    const val repository: String = "https://github.com/theSimpleCoder37/PenguinIQAI"
    /**
     * Official website, from the single configurable constant in
     * net/RemoteConfig.kt. Null (empty constant) hides the row entirely,
     * so the About screen never shows a dead link.
     */
    val website: String? = OFFICIAL_WEBSITE_URL.ifBlank { null }

    val whatsapp: String? = "https://chat.whatsapp.com/D6hEVt2S6wOF2p5bdUp7Q3"
    val instagram: String? = "https://www.instagram.com/walkwithrehan"
    val github: String? = "https://github.com/theSimpleCoder37"
    val linkedin: String? = "https://www.linkedin.com/in/rehan-sayyed1102"
}
