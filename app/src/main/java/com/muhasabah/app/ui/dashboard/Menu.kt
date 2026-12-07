package com.muhasabah.app.ui.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.Book
import androidx.compose.ui.graphics.vector.ImageVector

class MenuItem(val label: String, val href: String, val icon: ImageVector, val short: String = label)
class MenuGroup(val title: String, val items: List<MenuItem>)

/** Same sections and role rules as the website's dashboard menu (NAV_GROUPS). */
fun menuGroups(role: String): List<MenuGroup> {
    val staff = role == "USTADH"
    return buildList {
        add(MenuGroup("আমলনামা", listOf(
            MenuItem("আজকের আমল", "/dashboard/amalnama", Icons.Rounded.TaskAlt),
            MenuItem("আমলের খাতা (দিনভিত্তিক)", "/dashboard/amalnama/grid", Icons.Rounded.GridView, "আমলের খাতা"),
            MenuItem("আগের দিনের আমল", "/dashboard/amalnama/history", Icons.Rounded.DateRange, "ইতিহাস"),
            MenuItem("আমার উন্নতি", "/dashboard/progress", Icons.Rounded.BarChart, "উন্নতি"),
            MenuItem("নামাজের সময়", "/dashboard/prayer", Icons.Rounded.Alarm, "নামাজ"),
        )))
        add(MenuGroup("পড়াশোনা", listOf(
            MenuItem("আল-কুরআন", "/quran", Icons.AutoMirrored.Rounded.MenuBook, "কুরআন"),
            MenuItem("হাদীস", "/dashboard/hadith", Icons.Rounded.AutoStories),
            MenuItem("হাদীস বুকমার্ক", "/dashboard/hadith/bookmarks", Icons.Rounded.Bookmarks, "বুকমার্ক"),
            MenuItem("আল্লাহর ৯৯ নাম", "/names-of-allah", Icons.Rounded.AutoAwesome, "৯৯ নাম"),
            MenuItem("নামাজের দু'আ ও অর্থ", "/prayer/duas", Icons.AutoMirrored.Rounded.ListAlt, "সালাতের দোয়া"),
            MenuItem("দোয়া ও যিকির", "/dua", Icons.Rounded.PanTool, "দোয়া"),
            MenuItem("মাহরাম তালিকা", "/mahram", Icons.Rounded.Diversity3, "মাহরাম"),
            MenuItem("কিতাবখানা (বই পড়ুন)", "/library", Icons.AutoMirrored.Rounded.LibraryBooks, "কিতাবখানা"),
            MenuItem("আমার বই পড়ার হিসাব", "/dashboard/books", Icons.Rounded.Book, "বই পড়া"),
            MenuItem("কুরআন ডাউনলোড", "/dashboard/offline", Icons.Rounded.WifiOff, "ডাউনলোড"),
            MenuItem("হিজরি ক্যালেন্ডার", "/calendar", Icons.Rounded.CalendarMonth, "ক্যালেন্ডার"),
        )))
        // No one-item sections: chat and settings join the communication group (each named for easy finding).
        val chat = MenuItem("গ্রুপ চ্যাট", "/dashboard/groups", Icons.Rounded.Groups, "গ্রুপ")
        val settings = MenuItem("সেটিংস ও থিম", "/dashboard/settings", Icons.Rounded.Palette, "সেটিংস")
        if (!staff) add(MenuGroup("উস্তাদজি, যোগাযোগ ও সেটিংস", listOf(
            MenuItem("উস্তাদজিকে বার্তা", "/dashboard/messages", Icons.Rounded.Forum, "বার্তা"),
            MenuItem("নোটিশ", "/dashboard/notices", Icons.Rounded.Campaign),
            MenuItem("উস্তাদজির মতামত", "/dashboard/reviews", Icons.Rounded.RateReview, "রিভিউ"),
            MenuItem("সবার অবস্থান (লিডারবোর্ড)", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents, "লিডারবোর্ড"),
            chat,
            settings,
        )))
        if (staff) add(MenuGroup("যোগাযোগ ও সেটিংস", listOf(
            MenuItem("সদস্যদের বার্তা", "/dashboard/ustad/messages", Icons.Rounded.Inbox, "বার্তা"),
            MenuItem("নোটিশ দিন", "/dashboard/ustad/notices", Icons.Rounded.Campaign, "নোটিশ"),
            MenuItem("মতামত লিখুন", "/dashboard/ustad/reviews", Icons.Rounded.RateReview, "রিভিউ"),
            chat,
            settings,
        )))
        if (staff) add(MenuGroup("উস্তাদ প্যানেল", listOf(
            MenuItem("সারসংক্ষেপ", "/dashboard/admin", Icons.Rounded.AdminPanelSettings),
            MenuItem("সদস্যদের আজকের অবস্থা", "/dashboard/ustad", Icons.Rounded.SupervisorAccount, "সদস্যরা"),
            MenuItem("লিডারবোর্ড (সবার অবস্থান)", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents, "লিডারবোর্ড"),
            MenuItem("আমলের তালিকা", "/dashboard/amal-items", Icons.Rounded.Checklist, "আমল তালিকা"),
            MenuItem("ব্যবহারকারী ব্যবস্থাপনা", "/dashboard/admin/members", Icons.Rounded.Groups, "ব্যবহারকারী"),
            MenuItem("সাইটের চেহারা (গ্লোবাল)", "/dashboard/admin/appearance", Icons.Rounded.Palette, "সাইটের থিম"),
            MenuItem("সিস্টেম সেটিংস", "/dashboard/admin/settings", Icons.Rounded.Settings, "সিস্টেম"),
        )))
    }
}
