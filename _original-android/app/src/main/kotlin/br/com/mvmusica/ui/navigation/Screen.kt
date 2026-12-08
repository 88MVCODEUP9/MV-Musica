package br.com.mvmusica.ui.navigation

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Search : Screen("search")
    data object Download : Screen("download")
    data object MeusMp3 : Screen("meus-mp3")
    data object Biblioteca : Screen("biblioteca")
    data object Playlists : Screen("playlists")
    data object Player : Screen("player")
    data object Configuracoes : Screen("configuracoes")
}
