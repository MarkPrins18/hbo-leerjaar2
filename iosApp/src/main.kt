package nl.carsharing.app

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController { App(IosPlatformSettings, iosDatabaseBuilder()) }
