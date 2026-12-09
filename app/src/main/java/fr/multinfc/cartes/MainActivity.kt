package fr.multinfc.cartes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.multinfc.cartes.ui.MultiNfcApp
import fr.multinfc.cartes.ui.theme.CartesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CartesTheme {
                MultiNfcApp()
            }
        }
    }
}
