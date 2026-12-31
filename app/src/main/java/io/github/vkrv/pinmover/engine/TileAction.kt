package io.github.vkrv.pinmover.engine

/**
 * Quick Settings tile decision. Stop always talks to the running service.
 * Start is attempted only when a last pin and setup allow it and a location
 * foreground service start is legal; otherwise the tile opens the app.
 */
object TileAction {
    fun decide(
        running: Boolean,
        lastPinPresent: Boolean,
        setupReady: Boolean,
        directStartAllowed: Boolean,
    ): TileCommand {
        if (running) return TileCommand.Stop
        if (!lastPinPresent || !setupReady) return TileCommand.OpenApp
        return if (directStartAllowed) TileCommand.StartDirect else TileCommand.OpenAppToStart
    }

    /**
     * Location foreground services need a visible activity on API 31+ unless
     * an exemption applies. A tile tap is not a documented while-in-use
     * exemption, so direct start is limited to API 26–30.
     */
    fun directStartAllowed(sdkInt: Int): Boolean = sdkInt < 31

    fun subtitle(running: Boolean): String = if (running) "Mock on" else "Mock off"
}

enum class TileCommand {
    Stop,
    StartDirect,
    OpenAppToStart,
    OpenApp,
}
