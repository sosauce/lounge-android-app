package com.sosauce.lounge.core.ssh

import net.schmizz.keepalive.KeepAliveProvider
import net.schmizz.keepalive.KeepAliveRunner
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.ConnectionException
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import java.io.IOException
import java.security.KeyPair
import java.security.PublicKey

private const val CONNECT_TIMEOUT_MS = 10_000
private const val KEEP_ALIVE_SECONDS = 15
private const val MAX_MISSED_KEEP_ALIVES = 3
private const val TERMINAL_TYPE = "xterm-256color"
private const val LOCALE = "en_US.UTF-8"

class UntrustedHostException(val hostKey: HostKey) : Exception()

class SshConnection(private val host: String, private val port: Int, private val trustedKey: String?) {
    private var rejectedKey: HostKey? = null

    private val client = SSHClient(
        DefaultConfig().apply { keepAliveProvider = KeepAliveProvider.KEEP_ALIVE }
    ).apply {
        connectTimeout = CONNECT_TIMEOUT_MS
        connection.keepAlive.keepAliveInterval = KEEP_ALIVE_SECONDS
        (connection.keepAlive as KeepAliveRunner).maxAliveCount = MAX_MISSED_KEEP_ALIVES
        addHostKeyVerifier(TrustedKeyVerifier())
    }

    fun connect() = try {
        client.connect(host, port)
    } catch (exception: IOException) {
        throw rejectedKey?.let(::UntrustedHostException) ?: exception
    }

    fun openShell(username: String, keyPair: KeyPair, columns: Int, rows: Int): Session.Shell {
        client.authPublickey(username, client.loadKeys(keyPair))
        val session = client.startSession()
        try {
            session.setEnvVar("LANG", LOCALE)
        } catch (exception: ConnectionException) {
            if (!client.isConnected) throw exception
        }
        session.allocatePTY(TERMINAL_TYPE, columns, rows, 0, 0, emptyMap())
        return session.startShell()
    }

    fun close() {
        try {
            client.close()
        } catch (_: IOException) {
        }
    }

    private inner class TrustedKeyVerifier : HostKeyVerifier {
        override fun verify(hostname: String, port: Int, key: PublicKey): Boolean {
            val hostKey = HostKey(key)
            val isTrusted = hostKey.text == trustedKey
            if (!isTrusted) rejectedKey = hostKey
            return isTrusted
        }

        override fun findExistingAlgorithms(hostname: String, port: Int): List<String> =
            listOfNotNull(trustedKey?.substringBefore(' '))
    }
}
