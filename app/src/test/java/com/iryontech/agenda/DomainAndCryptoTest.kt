package com.iryontech.agenda

import com.iryontech.agenda.backup.BackupCryptoManager
import com.iryontech.agenda.domain.util.CurrencyUtils
import com.iryontech.agenda.domain.util.DateTimeUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class DomainAndCryptoTest {

    @Test
    fun `currency parsing distinguishes blank from zero`() {
        assertNull(CurrencyUtils.parseToCents(""))
        assertNull(CurrencyUtils.parseToCents("   "))
        assertEquals(0L, CurrencyUtils.parseToCents("0"))
        assertEquals(0L, CurrencyUtils.parseToCents("0,00"))
        assertEquals(15050L, CurrencyUtils.parseToCents("150,50"))
        assertEquals(125000L, CurrencyUtils.parseToCents("R$ 1.250,00"))
    }

    @Test
    fun `backup encryption and decryption roundtrip works`() {
        val crypto = BackupCryptoManager()
        val payload = "{\"test\":\"Agenda IryonTech\"}".toByteArray(Charsets.UTF_8)
        val encrypted = crypto.encrypt(payload, "senhaForte123")

        assertTrue(crypto.isValidBackupHeader(encrypted))
        assertFalse(crypto.isValidBackupHeader("invalid".toByteArray()))

        val decrypted = crypto.decrypt(encrypted, "senhaForte123")
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun `week range starts on monday and ends on sunday`() {
        val wednesday = LocalDate.of(2026, 11, 25)
        val (start, end) = DateTimeUtils.weekRange(wednesday)
        assertEquals(LocalDate.of(2026, 11, 23), start)
        assertEquals(LocalDate.of(2026, 11, 29), end)
    }

    @Test
    fun `epoch conversion preserves local date and time`() {
        val date = LocalDate.of(2026, 11, 30)
        val time = LocalTime.of(14, 30)
        val millis = DateTimeUtils.toEpochMillis(date, time)
        assertEquals(date, DateTimeUtils.toLocalDate(millis))
        assertEquals(time, DateTimeUtils.toLocalTime(millis))
    }
}
