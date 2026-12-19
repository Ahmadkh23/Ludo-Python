package com.eduludo.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The encryption of the question data stays safe after the key cache (Iteration 3, NFR-01 start-up time). */
class CryptoBoxTest {

    @Test
    void theSameTextGivesDifferentCipherTextsEveryTime() {
        CryptoBox box = new CryptoBox("secret".toCharArray());
        String a = box.encrypt("v1|2|abc");
        String b = box.encrypt("v1|2|abc");
        assertNotEquals(a, b, "a new random IV for every value");
        assertEquals("v1|2|abc", box.decrypt(a));
        assertEquals("v1|2|abc", box.decrypt(b));
    }

    @Test
    void anotherBoxWithTheSameSecretReadsTheValuesButUsesItsOwnSalt() {
        String written = new CryptoBox("secret".toCharArray()).encrypt("owner-1");
        CryptoBox later = new CryptoBox("secret".toCharArray());
        assertEquals("owner-1", later.decrypt(written), "values of an earlier start are still readable");
        byte[] first = Base64.getDecoder().decode(written);
        byte[] second = Base64.getDecoder().decode(later.encrypt("owner-1"));
        boolean sameSalt = true;
        for (int i = 4; i < 20; i++) {
            sameSalt &= first[i] == second[i];
        }
        assertTrue(!sameSalt, "each box has its own random salt");
    }

    @Test
    void aWrongSecretOrAChangedValueIsStillRejected() {
        String written = new CryptoBox("secret".toCharArray()).encrypt("v1|0|x");
        assertThrows(SecurityException.class, () -> new CryptoBox("other".toCharArray()).decrypt(written));
        byte[] bytes = Base64.getDecoder().decode(written);
        bytes[bytes.length - 1] ^= 1;
        String changed = Base64.getEncoder().encodeToString(bytes);
        assertThrows(SecurityException.class, () -> new CryptoBox("secret".toCharArray()).decrypt(changed));
    }

    @Test
    void manyValuesAreFastBecauseTheKeyIsDerivedOnce() {
        CryptoBox box = new CryptoBox("secret".toCharArray());
        long start = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            assertEquals("v" + i, box.decrypt(box.encrypt("v" + i)));
        }
        long ms = (System.nanoTime() - start) / 1_000_000;
        // Deriving the key for every value (400 PBKDF2 runs of 65,536 rounds) takes well over 10 s;
        // the limit is generous so a slow computer with the coverage agent still passes.
        assertTrue(ms < 8000, "200 encrypt + decrypt took " + ms + " ms");
    }
}
