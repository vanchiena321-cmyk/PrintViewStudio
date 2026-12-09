package app.orcaandroid.core

/** Offline-first Play beta: account-backed printer cloud and preset sync are disabled. */
const val CLOUD_ACCOUNTS_ENABLED = false

/** First Play release: no physical printer connection, discovery, upload or monitoring. */
const val PRINTER_CONNECTIONS_ENABLED = false

/** First Play release: no embedded third-party model websites or their sign-in flows. */
const val MODEL_BROWSER_ENABLED = false

/** Offline-first Play beta: no AI/MCP server, including local and LAN listeners. */
const val AI_MCP_ENABLED = false

/** Offline Play release: printer profiles are bundled or imported from local files only. */
const val ONLINE_PROFILE_UPDATES_ENABLED = false
