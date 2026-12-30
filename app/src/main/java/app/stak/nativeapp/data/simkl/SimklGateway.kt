package app.stak.nativeapp.data.simkl

import app.stak.nativeapp.data.net.SimklClient

/**
 * Authorized access to the Simkl API: attaches the token, refreshes once on a 401 and enforces
 * the write scope before user actions are attempted.
 */
class SimklGateway(
    private val client: SimklClient,
    private val auth: SimklAuth,
) {
    val api: SimklClient get() = client
    val hasWriteScope: Boolean get() = auth.scopeHasWrite()

    suspend fun <T> read(block: suspend (token: String) -> T): T = authed(write = false, block)

    suspend fun <T> write(block: suspend (token: String) -> T): T {
        if (!auth.scopeHasWrite()) throw SimklError.InsufficientScope()
        return authed(write = true, block)
    }

    private suspend fun <T> authed(write: Boolean, block: suspend (token: String) -> T): T {
        val token = auth.ensureAccessToken()
        return try {
            block(token)
        } catch (error: SimklError.Unauthorized) {
            if (error.error == "user_token_required") throw error
            val fresh = try {
                auth.refreshAfterUnauthorized()
            } catch (refreshError: SimklError.NeedsReauth) {
                throw refreshError
            }
            try {
                block(fresh)
            } catch (second: SimklError.Unauthorized) {
                throw SimklError.NeedsReauth()
            }
        }
    }
}
