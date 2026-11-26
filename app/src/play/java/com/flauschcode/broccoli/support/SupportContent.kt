package com.flauschcode.broccoli.support

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.flauschcode.broccoli.BuildConfig
import com.flauschcode.broccoli.R
import com.flauschcode.broccoli.ui.components.SegItem

@Composable
fun SupportContent() {
    val context = LocalContext.current
    Column {
        SegItem(0, 2, stringResource(R.string.support_the_app_give_feedback), supporting = stringResource(R.string.support_the_app_give_feedback_text), leading = { Icon(Icons.Outlined.StarRate, null) }, onClick = {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + BuildConfig.APPLICATION_ID)))
            } catch (e: ActivityNotFoundException) {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.store_url))))
            }
        })
        SegItem(1, 2, stringResource(R.string.support_the_app_tell_your_friends), supporting = stringResource(R.string.support_the_app_tell_your_friends_text), leading = { Icon(Icons.Outlined.Share, null) }, onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, context.getString(R.string.store_url)), null))
        })
    }
}
