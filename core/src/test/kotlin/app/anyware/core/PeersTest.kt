package app.anyware.core

import app.anyware.core.net.Ipv4Ranges
import app.anyware.core.peers.ConfigIdentity
import app.anyware.core.peers.ConfigSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeersTest {

    private data class Cfg(val name: String, val id: String, val failures: Int = 0)

    private val a = Cfg("US-1", "aaa")
    private val b = Cfg("US-2", "bbb", failures = 1)
    private val c = Cfg("US-3", "ccc")

    @Test fun freeConfigsComeFirst() {
        val s = ConfigSelector.order(listOf(a, b, c), { it.id }, busyIds = setOf("aaa"), failures = { it.failures })
        assertEquals(listOf(c, b, a), s.ordered)
        assertEquals(setOf(a), s.busy)
    }

    @Test fun allBusyStillTriesThemLast() {
        val s = ConfigSelector.order(listOf(a, b), { it.id }, busyIds = setOf("aaa", "bbb"), failures = { it.failures })
        assertEquals(listOf(a, b), s.ordered)
        assertEquals(setOf(a, b), s.busy)
    }

    @Test fun noPeersMeansFailureOrder() {
        val s = ConfigSelector.order(listOf(b, a, c), { it.id }, busyIds = emptySet(), failures = { it.failures })
        assertEquals(listOf(a, c, b), s.ordered)
        assertTrue(s.busy.isEmpty())
    }

    @Test fun unknownIdentityCountsAsFree() {
        val s = ConfigSelector.order(listOf(a, b), { if (it == a) null else it.id }, busyIds = setOf("bbb"))
        assertEquals(listOf(a, b), s.ordered)
    }

    @Test fun identityFollowsTheClientKey() {
        val one = ConfigIdentity.of("nLx6CLIENTKEY1=")
        assertEquals(one, ConfigIdentity.of(" nLx6CLIENTKEY1= "))
        assertNotEquals(one, ConfigIdentity.of("nLx6CLIENTKEY2="))
        assertEquals(16, one.length)
    }

    @Test fun localRangesStayOffTheTunnel() {
        val allowed = Ipv4Ranges.subtract("0.0.0.0/0", Ipv4Ranges.LOCAL, keep = listOf("10.2.0.1/32"))
        for (ip in listOf("192.168.0.23", "10.0.0.5", "172.16.4.4", "172.31.255.255", "169.254.1.1")) assertFalse(ip, Ipv4Ranges.contains(allowed, ip))
        for (ip in listOf("8.8.8.8", "1.1.1.1", "172.15.255.255", "172.32.0.0", "192.169.0.0", "255.255.255.255", "0.0.0.0", "10.2.0.1")) assertTrue(ip, Ipv4Ranges.contains(allowed, ip))
        assertTrue("${allowed.size} routes", allowed.size < 120)
    }
}
