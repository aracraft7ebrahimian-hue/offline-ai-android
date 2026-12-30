package com.offlineai.app.ui.screens.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlineai.app.R
import com.offlineai.app.core.config.AppConfig
import com.offlineai.app.ui.components.ModernCard
import com.offlineai.app.ui.components.PersianScreenTopBar
import com.offlineai.app.ui.components.StatusPill
import com.offlineai.app.ui.theme.BrandCyan
import com.offlineai.app.ui.theme.BrandGradientDiagonal
import com.offlineai.app.ui.theme.StatusSuccess

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val features = listOf(
        "تبدیل صدای فارسی به متن (ضبط زنده و فایل صوتی) کاملاً آفلاین",
        "چت دوحالته: شاردی آفلاین روی گوشی و شاردی آنلاین با توکن شخصی شما",
        "چهار ایجنت آفلاین مرحله‌به‌مرحله (یادداشت، متن، فایل و گزارش روزانه)",
        "ترجمه آفلاین فارسی و انگلیسی از متن، صدا و عکس",
        "خلاصه‌سازی کوتاه و مفصل و اصلاح نگارشی بدون افزودن اطلاعات جعلی",
        "تولید زیرنویس استاندارد SRT از ویدیوهای گوشی",
        "خواندن عکس و متن (OCR) آفلاین فارسی و انگلیسی با برش تصویر",
        "جستجوی معنایی در کل تاریخچه و ویجت سریع صفحه اصلی"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        PersianScreenTopBar(
            title = "درباره شاردی",
            subtitle = "${AppConfig.APP_BRAND_EN} • ${AppConfig.APP_VERSION_LABEL}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.shardy_logo),
                        contentDescription = "لوگوی Shardy",
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                    Text(
                        text = AppConfig.APP_BRAND_EN,
                        style = MaterialTheme.typography.displaySmall.copy(
                            brush = com.offlineai.app.ui.theme.LocalExtendedColors.current.accentBrush
                        )
                    )
                    Text(
                        text = AppConfig.APP_TAGLINE_FA,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = AppConfig.APP_VERSION_LABEL,
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                        StatusPill(
                            text = "AGPL-3.0",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            item {
                ModernCard(highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Shield, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تعهد شفاف حریم خصوصی شاردی", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "بخش آفلاین شاردی تمام پردازش‌های صدا، متن، عکس، جستجو و ایجنت را ۱۰۰٪ روی سخت‌افزار گوشی شما انجام می‌دهد و هیچ داده‌ای به بیرون ارسال نمی‌کند. بخش آنلاین و صوت آنلاین فقط زمانی که خودتان انتخاب کنید و با کلید شخصی رمزنگاری‌شده شما عمل می‌کنند.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("لایسنس اوپن‌سورس و ذکر منبع", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "شاردی تحت مجوز GNU Affero General Public License v3.0 (AGPL-3.0) به‌صورت کاملاً متن‌باز منتشر می‌شود. کپی‌رایت، فایل LICENSE و NOTICE در مخزن پروژه حفظ شده‌اند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "منبع معماری طراحی (چهار طراحی لیکویید گلس، بنتو، پیکسل و قدیمی) و مانیتور زنده دستگاه: مخزن متن‌باز ZedSecure (github.com/CluvexStudio/ZedSecure) — Copyright © 2026 CluvexStudio تحت لایسنس AGPL-3.0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                ModernCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("قابلیت‌های اصلی شاردی", style = MaterialTheme.typography.titleMedium)
                        features.forEach { feat ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = feat,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}
