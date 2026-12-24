package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ScrubTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Friend lost connection from /203.0.113.7:51234 | 203.0.113.7",
            "host.example.net/203.0.113.7:25565 refused | host.example.net",
            "UDP connection with /[2001:db8:0:0:0:0:0:1%eth0]:55555 failed | 2001:db8",
            "from [fe80::1ff:fe23:4567:890a]:25565 | fe80",
            "UUID of player is 069a79f4-44e9-4726-a5be-fca90e38aaf5 | 069a79f4",
            "accessToken=abcdef123456 expired | abcdef123456",
            "Authorization: Bearer abcdef123456 | abcdef123456",
            "session eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0 bad | eyJhbGci",
            "could not read C:\\Users\\somebody\\server\\world | somebody",
            "could not read /home/somebody/server | somebody",
            "mail me@example.org | me@example.org",
            "Command exception: /msg Friend meet me at the base | meet me",
            "Chat message 'meet me' was not signed | meet me"})
    void whatMustNotBeKeptIsNot(String text, String secret) {
        assertFalse(Scrub.text(text).contains(secret), Scrub.text(text));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Can't keep up! Is the server overloaded? Running 2034ms or 40 ticks behind",
            "Mismatch in destroy block pos: BlockPos{x=1, y=64, z=-3}",
            "sable 2.0.5+mc1.21.1 wants neoforge 21.1.249",
            "Failed to load ascension_combat:sword_of_the_ruined_king",
            "at 12:34:56 the ship stood in minecraft:the_nether"})
    void whatHelpsStays(String text) {
        assertEquals(text, Scrub.text(text));
    }

    @Test
    void aCommandKeepsItsName() {
        assertEquals("Command exception: /msg ...", Scrub.text("Command exception: /msg Friend hello"));
    }

    @Test
    void aVeryLongTextIsCut() {
        assertEquals(4003, Scrub.text("a ".repeat(5000)).length());
    }
}
