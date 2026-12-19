package hr.primelink.sipclient.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hr.primelink.sipclient.sip.SipManager
import hr.primelink.sipclient.ui.accounts.AccountFormScreen
import hr.primelink.sipclient.ui.call.CallScreen
import hr.primelink.sipclient.ui.contacts.ContactsScreen
import hr.primelink.sipclient.ui.messages.ConversationScreen
import hr.primelink.sipclient.ui.messages.MessagesScreen
import hr.primelink.sipclient.ui.messages.NewMessageScreen
import hr.primelink.sipclient.ui.accounts.AccountsScreen
import hr.primelink.sipclient.ui.dialer.DialerScreen
import hr.primelink.sipclient.ui.recents.RecentsScreen
import hr.primelink.sipclient.ui.settings.AboutScreen
import hr.primelink.sipclient.ui.settings.SettingsScreen
import hr.primelink.sipclient.ui.theme.AppTheme

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Dialer("dialer", "Biranje", Icons.Rounded.Dialpad),
    Recents("recents", "Nedavni", Icons.Rounded.History),
    Contacts("contacts", "Kontakti", Icons.Rounded.PersonOutline),
    Messages("messages", "Poruke", Icons.Rounded.ChatBubbleOutline),
}

private const val ROUTE_ACCOUNTS = "accounts"
private const val ROUTE_ACCOUNT_NEW = "accounts/new"
private const val ROUTE_ACCOUNT_EDIT = "accounts/edit/{id}"
private const val ROUTE_CHAT = "chat/{number}"

@Composable
fun SipApp() {
    val nav = rememberNavController()
    val c = AppTheme.colors
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == route }
    val call by SipManager.call.collectAsStateWithLifecycle()
    val chats by SipManager.chats.collectAsStateWithLifecycle()
    val unread = chats.sumOf { it.unread }
    val openChat by SipManager.openChatRequest.collectAsStateWithLifecycle()
    LaunchedEffect(openChat) {
        openChat?.let {
            nav.navigate("chat/" + Uri.encode(it))
            SipManager.openChatRequest.value = null
        }
    }

    // Za vrijeme poziva tipka Natrag ne zatvara ekran poziva
    BackHandler(enabled = call != null) { }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = c.bg,
        bottomBar = {
            if (showBar) {
                Column {
                    HorizontalDivider(color = c.line)
                    NavigationBar(containerColor = c.surface) {
                        Tab.entries.forEach { tab ->
                            val selected = tab.route == route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    nav.navigate(tab.route) {
                                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    if (tab == Tab.Messages && unread > 0) {
                                        BadgedBox(badge = { Badge { Text(unread.coerceAtMost(99).toString()) } }) {
                                            Icon(tab.icon, contentDescription = null)
                                        }
                                    } else {
                                        Icon(tab.icon, contentDescription = null)
                                    }
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.accentInk,
                                    selectedTextColor = c.accentInk,
                                    indicatorColor = c.accentSoft,
                                    unselectedIconColor = c.muted,
                                    unselectedTextColor = c.muted,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Tab.Dialer.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Tab.Dialer.route) {
                DialerScreen(
                    onOpenAccounts = { nav.navigate(ROUTE_ACCOUNTS) },
                    onOpenSettings = { nav.navigate("settings") },
                )
            }
            composable(Tab.Recents.route) { RecentsScreen() }
            composable(Tab.Contacts.route) { ContactsScreen() }
            composable(Tab.Messages.route) {
                MessagesScreen(
                    onOpen = { number -> nav.navigate("chat/" + Uri.encode(number)) },
                    onNew = { nav.navigate("newchat") },
                )
            }
            composable("newchat") {
                NewMessageScreen(
                    onPick = { number ->
                        nav.navigate("chat/" + Uri.encode(number)) {
                            popUpTo("newchat") { inclusive = true }
                        }
                    },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(ROUTE_CHAT) { entry ->
                ConversationScreen(
                    number = entry.arguments?.getString("number").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable("settings") {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onAccounts = { nav.navigate(ROUTE_ACCOUNTS) },
                    onAbout = { nav.navigate("about") },
                )
            }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(ROUTE_ACCOUNTS) {
                AccountsScreen(
                    onBack = { nav.popBackStack() },
                    onAddManual = { nav.navigate(ROUTE_ACCOUNT_NEW) },
                    onEdit = { id -> nav.navigate("accounts/edit/" + Uri.encode(id)) },
                )
            }
            composable(ROUTE_ACCOUNT_NEW) { AccountFormScreen(editId = null, onDone = { nav.popBackStack() }) }
            composable(ROUTE_ACCOUNT_EDIT) { entry ->
                AccountFormScreen(
                    editId = entry.arguments?.getString("id"),
                    onDone = { nav.popBackStack() },
                )
            }
        }
    }
    call?.let { CallScreen(it) }
    }
}
