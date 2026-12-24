package com.eduludo.service;

import com.eduludo.Model.PlayerColor;
import com.eduludo.Model.Profile;
import com.eduludo.persistence.ProfileRepository;
import com.eduludo.persistence.SqliteProfileRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SRS FR-12.1 player profiles: create, change colour, delete; names follow FR-1.2 and are unique ignoring case. */
class ProfileServiceTest {

    @TempDir
    Path dir;

    private ProfileService sqlite() {
        return new ProfileService(new SqliteProfileRepository(dir.resolve("profiles.db")));
    }

    @Test
    @DisplayName("FR-12.1 a profile is created, recoloured and deleted, and stays in the database between starts")
    void createChangeAndDeleteAreStoredInSqlite() {
        ProfileService first = sqlite();
        first.create("Dana", PlayerColor.GREEN);
        first.create("omar", PlayerColor.RED);
        ProfileService second = sqlite(); // a new start reads the same file
        assertEquals(List.of(new Profile("Dana", PlayerColor.GREEN), new Profile("omar", PlayerColor.RED)), second.list(),
                "sorted by name, ignoring case");
        second.changeColour("DANA", PlayerColor.BLUE);
        assertEquals(PlayerColor.BLUE, sqlite().find("dana").orElseThrow().colour(), "found ignoring case");
        second.delete("Omar");
        assertEquals(List.of("Dana"), sqlite().list().stream().map(Profile::name).toList());
        assertTrue(Files.exists(dir.resolve("profiles.db")));
    }

    @Test
    @DisplayName("FR-12.1 names are unique ignoring case")
    void aSecondProfileWithTheSameNameIsRefused() {
        ProfileService s = sqlite();
        s.create("Kasem", PlayerColor.YELLOW);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> s.create("KASEM", PlayerColor.RED));
        assertTrue(e.getMessage().contains("already exists"), e.getMessage());
        assertEquals(1, s.list().size());
    }

    @Test
    @DisplayName("FR-1.2 name rules apply to profiles: 1-20 characters, no comma, quotation mark or line break")
    void invalidNamesAreRefused() {
        ProfileService s = new ProfileService(ProfileRepository.inMemory());
        for (String bad : List.of("", "   ", "a".repeat(21), "Dana,Levi", "Say \"hi\"", "two\nlines")) {
            assertThrows(IllegalArgumentException.class, () -> s.create(bad, PlayerColor.RED), bad);
        }
        s.create("a".repeat(20), PlayerColor.RED);
        assertEquals(1, s.list().size(), "20 characters is the longest valid name");
    }

    @Test
    @DisplayName("changing or deleting a profile that does not exist is refused")
    void unknownProfilesAreReported() {
        ProfileService s = sqlite();
        assertThrows(IllegalArgumentException.class, () -> s.changeColour("nobody", PlayerColor.RED));
        assertThrows(IllegalArgumentException.class, () -> s.delete("nobody"));
        assertFalse(s.find("nobody").isPresent());
    }
}
