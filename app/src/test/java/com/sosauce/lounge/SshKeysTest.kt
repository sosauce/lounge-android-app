package com.sosauce.lounge

import com.sosauce.lounge.core.ssh.HostKey
import com.sosauce.lounge.core.ssh.SshKeys
import com.sosauce.lounge.core.ssh.toOpenSsh
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

private const val OPENSSH_KEY = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIAzOnERK/oke0zQ7U2RltEkGy3Q/zTgSgozDlgClaASp"
private const val OPENSSH_FINGERPRINT = "SHA256:SI/PD554Yzo3zl3ZR9hcvV/doY2azDVwHpfdjMr8KJw"

class SshKeysTest {

    @Test
    fun `restores the generated key pair`() {
        val generated = SshKeys.generate()
        val restored = SshKeys.restore(generated.private.encoded, "${generated.public.toOpenSsh()} lounge")
        assertArrayEquals(generated.private.encoded, restored.private.encoded)
        assertEquals(generated.public.toOpenSsh(), restored.public.toOpenSsh())
    }

    @Test
    fun `shows the same key and fingerprint as ssh-keygen`() {
        val publicKey = SshKeys.restore(SshKeys.generate().private.encoded, OPENSSH_KEY).public
        val hostKey = HostKey(publicKey)
        assertEquals(OPENSSH_KEY, hostKey.text)
        assertEquals(OPENSSH_FINGERPRINT, hostKey.fingerprint)
        assertEquals("/etc/ssh/ssh_host_ed25519_key.pub", hostKey.macFile)
    }
}
