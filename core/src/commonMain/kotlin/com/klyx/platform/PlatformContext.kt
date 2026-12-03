package com.klyx.platform

import androidx.compose.runtime.ProvidableCompositionLocal

expect abstract class PlatformContext

expect val LocalPlatformContext: ProvidableCompositionLocal<PlatformContext>
