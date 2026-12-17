package app.tuloka.data.local.database

/**
 * Schema version this build of Tuloka expects. Used by the [TeleDriveDatabase] annotation and by
 * the desktop startup guard that refuses to open a database written by a newer version.
 * Bump together with the exported schema directory (schemas/.../N.json).
 */
const val TULOKA_DATABASE_VERSION = 32
