package br.com.mvmusica.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun StorageAccessCard(onAllow: () -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text("Permita acesso ao áudio para encontrar suas músicas, inclusive os MP3 de uma instalação anterior.")
        Button(onClick = onAllow) { Text("Permitir acesso às músicas") }
    }
}
