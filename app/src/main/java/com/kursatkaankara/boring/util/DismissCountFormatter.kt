package com.kursatkaankara.boring.util

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.core.content.ContextCompat
import com.kursatkaankara.boring.R
import java.util.Locale

object DismissCountFormatter {

    fun formatTodayCount(context: Context, count: Int): CharSequence {
        val fullText = context.resources.getQuantityString(R.plurals.dismiss_count_today, count, count)
        val countStr = String.format(Locale.getDefault(), "%d", count)
        val startIndex = fullText.indexOf(countStr)

        if (startIndex < 0) {
            return fullText
        }

        val spannable = SpannableString(fullText)
        val highlightColor = ContextCompat.getColor(context, R.color.text_primary)
        spannable.setSpan(
            ForegroundColorSpan(highlightColor),
            startIndex,
            startIndex + countStr.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        return spannable
    }
}
