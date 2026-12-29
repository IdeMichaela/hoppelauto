package com.github.idemichaela.hoppelauto

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Grundlage für Tests mit Android: überall dieselbe Version, ein deutsches Handy im Querformat, und es wird wirklich gezeichnet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-w800dp-h360dp-land-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class AndroidTest
