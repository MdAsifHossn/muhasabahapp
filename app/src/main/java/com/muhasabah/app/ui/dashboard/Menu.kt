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

class MenuItem(val label: String, val href: String, val icon: ImageVector)
class MenuGroup(val title: String, val items: List<MenuItem>)

/** Same sections and role rules as the website's dashboard menu (NAV_GROUPS). */
fun menuGroups(role: String): List<MenuGroup> {
    val staff = role == "USTADH"
    return buildList {
        add(MenuGroup("আমলনামা", listOf(
            MenuItem("আজকের আমল", "/dashboard/amalnama", Icons.Rounded.TaskAlt),
            MenuItem("আমলের খাতা (দিনভিত্তিক)", "/dashboard/amalnama/grid", Icons.Rounded.GridView),
            MenuItem("আগের দিনের আমল", "/dashboard/amalnama/history", Icons.Rounded.DateRange),
            MenuItem("আমার উন্নতি", "/dashboard/progress", Icons.Rounded.BarChart),
            MenuItem("নামাজের সময়", "/dashboard/prayer", Icons.Rounded.Alarm),
        )))
        add(MenuGroup("পড়াশোনা", listOf(
            MenuItem("আল-কুরআন", "/quran", Icons.AutoMirrored.Rounded.MenuBook),
            MenuItem("হাদীস", "/dashboard/hadith", Icons.Rounded.AutoStories),
            MenuItem("হাদীস বুকমার্ক", "/dashboard/hadith/bookmarks", Icons.Rounded.Bookmarks),
            MenuItem("আল্লাহর ৯৯ নাম", "/names-of-allah", Icons.Rounded.AutoAwesome),
            MenuItem("নামাজের দু'আ ও অর্থ", "/prayer/duas", Icons.AutoMirrored.Rounded.ListAlt),
            MenuItem("দোয়া ও যিকির", "/dua", Icons.Rounded.PanTool),
            MenuItem("মাহরাম তালিকা", "/mahram", Icons.Rounded.Diversity3),
            MenuItem("কিতাবখানা (বই পড়ুন)", "/library", Icons.AutoMirrored.Rounded.LibraryBooks),
            MenuItem("আমার বই পড়ার হিসাব", "/dashboard/books", Icons.Rounded.Book),
            MenuItem("নেট ছাড়া কুরআন", "/dashboard/offline", Icons.Rounded.WifiOff),
            MenuItem("হিজরি ক্যালেন্ডার", "/calendar", Icons.Rounded.CalendarMonth),
        )))
        add(MenuGroup("যোগাযোগ", listOf(MenuItem("গ্রুপ চ্যাট", "/dashboard/groups", Icons.Rounded.Groups))))
        add(MenuGroup("অ্যাকাউন্ট", listOf(MenuItem("সেটিংস ও থিম", "/dashboard/settings", Icons.Rounded.Palette))))
        if (!staff) add(MenuGroup("উস্তাদজি", listOf(
            MenuItem("উস্তাদজিকে বার্তা", "/dashboard/messages", Icons.Rounded.Forum),
            MenuItem("নোটিশ", "/dashboard/notices", Icons.Rounded.Campaign),
            MenuItem("উস্তাদজির মতামত", "/dashboard/reviews", Icons.Rounded.RateReview),
            MenuItem("সবার অবস্থান (লিডারবোর্ড)", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents),
        )))
        if (staff) add(MenuGroup("উস্তাদ প্যানেল", listOf(
            MenuItem("সারসংক্ষেপ", "/dashboard/admin", Icons.Rounded.AdminPanelSettings),
            MenuItem("সদস্যদের আজকের অবস্থা", "/dashboard/ustad", Icons.Rounded.SupervisorAccount),
            MenuItem("লিডারবোর্ড (সবার অবস্থান)", "/dashboard/leaderboard", Icons.Rounded.EmojiEvents),
            MenuItem("সদস্যদের বার্তা", "/dashboard/ustad/messages", Icons.Rounded.Inbox),
            MenuItem("মতামত লিখুন", "/dashboard/ustad/reviews", Icons.Rounded.RateReview),
            MenuItem("নোটিশ দিন", "/dashboard/ustad/notices", Icons.Rounded.Campaign),
            MenuItem("আমলের তালিকা", "/dashboard/amal-items", Icons.Rounded.Checklist),
            MenuItem("ব্যবহারকারী ব্যবস্থাপনা", "/dashboard/admin/members", Icons.Rounded.Groups),
            MenuItem("সাইটের চেহারা (গ্লোবাল)", "/dashboard/admin/appearance", Icons.Rounded.Palette),
            MenuItem("সিস্টেম সেটিংস", "/dashboard/admin/settings", Icons.Rounded.Settings),
        )))
    }
}
