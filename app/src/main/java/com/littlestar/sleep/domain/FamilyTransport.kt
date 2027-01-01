package com.littlestar.sleep.domain

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.Date
import javax.net.ssl.*
import javax.security.auth.x500.X500Principal
import org.json.JSONObject

internal object FamilyTransport {
    private const val ALIAS = "LittleStarSleepFamily"
    private const val PORT = 38726

    fun addresses(): List<String> = NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { it.isUp && !it.isLoopback }.flatMap { it.inetAddresses.asSequence() }
        .filterIsInstance<Inet4Address>().filter { !it.isLinkLocalAddress }
        .mapNotNull { it.hostAddress }.distinct().toList()

    fun listen(): Pair<SSLServerSocket, String> {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!keys.containsAlias(ALIAS)) {
            val generator = KeyPairGenerator.getInstance("EC", "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                .setCertificateSubject(X500Principal("CN=LittleStarSleep"))
                .setCertificateSerialNumber(BigInteger.ONE)
                .setCertificateNotBefore(Date(0))
                .setCertificateNotAfter(Date(4102444800000L))
                .build()
            generator.initialize(spec)
            generator.generateKeyPair()
        }
        val entry = keys.getEntry(ALIAS, null) as KeyStore.PrivateKeyEntry
        return listen(entry, InetSocketAddress(PORT))
    }

    internal fun listen(entry: KeyStore.PrivateKeyEntry, address: InetSocketAddress): Pair<SSLServerSocket, String> {
        val cert = entry.certificate as X509Certificate
        val manager = object : X509ExtendedKeyManager() {
            override fun getPrivateKey(alias: String?) = if (alias == ALIAS) entry.privateKey else null
            override fun getCertificateChain(alias: String?) = if (alias == ALIAS) arrayOf(cert) else null
            override fun getServerAliases(type: String?, issuers: Array<out Principal>?) =
                if (type == "EC") arrayOf(ALIAS) else null
            override fun chooseServerAlias(type: String?, issuers: Array<out Principal>?, socket: Socket?) =
                getServerAliases(type, issuers)?.firstOrNull()
            override fun chooseEngineServerAlias(type: String?, issuers: Array<out Principal>?, engine: SSLEngine?) =
                getServerAliases(type, issuers)?.firstOrNull()
            override fun getClientAliases(type: String?, issuers: Array<out Principal>?): Array<String>? = null
            override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String? = null
        }
        val tls = SSLContext.getInstance("TLS").apply { init(arrayOf(manager), null, null) }
        val server = tls.serverSocketFactory.createServerSocket() as SSLServerSocket
        server.reuseAddress = true
        server.enabledProtocols = server.supportedProtocols.filter { it == "TLSv1.2" || it == "TLSv1.3" }.toTypedArray()
        server.bind(address, 6)
        return server to FamilyProtocol.encode(cert.encoded)
    }

    fun exchange(peer: JSONObject, request: JSONObject, port: Int = PORT): JSONObject {
        val bytes = Base64.getUrlDecoder().decode(peer.getString("cert"))
        val anchor = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(bytes))
        val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setCertificateEntry("host", anchor)
        }
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(store) }
        val tls = SSLContext.getInstance("TLS").apply { init(null, factory.trustManagers, null) }
        val host = peer.getString("host").trim()
        require(host.matches(Regex("[a-zA-Z0-9.:-]{1,253}")))
        val response = (tls.socketFactory.createSocket() as SSLSocket).use { socket ->
            socket.soTimeout = 12000
            socket.connect(InetSocketAddress(host, port), 7000)
            socket.startHandshake()
            check(socket.session.peerCertificates.first() == anchor)
            FamilyProtocol.write(socket.outputStream, request)
            FamilyProtocol.read(socket.inputStream)
        }
        check(!response.has("error")) { "邀请已失效或共享已停止" }
        return response
    }
}
