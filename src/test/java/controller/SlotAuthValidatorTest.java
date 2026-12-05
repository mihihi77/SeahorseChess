package controller;

import model.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SlotAuthValidatorTest {

    @BeforeEach
    void setUp() {
        SessionManager.logout();
    }

    @AfterEach
    void tearDown() {
        SessionManager.logout();
    }

    private static Player createRegisteredPlayer(int id, String username, String displayName) {
        Player p = new Player();
        p.setPlayerId(id);
        p.setUsername(username);
        p.setName(displayName);
        return p;
    }

    @Test
    @DisplayName("Valid friend sign-in on an empty guest slot succeeds")
    void validFriendSignIn_returnsNull() {
        Player host = createRegisteredPlayer(1, "alice", "Alice");
        SessionManager.login(host);

        Player friend = createRegisteredPlayer(2, "bob", "Bob");
        Integer[] slotPlayerIds = {1, null, null, null};

        String error = SlotAuthValidator.validateSlotSignIn(friend, 1, slotPlayerIds);

        assertNull(error);
    }

    @Test
    @DisplayName("Null or unpersisted player account is rejected")
    void nullOrInvalidCandidate_returnsInvalidAccountError() {
        Integer[] slotPlayerIds = {1, null, null, null};
        Player unpersisted = createRegisteredPlayer(0, "ghost", "Ghost");

        assertEquals("invalid player account!",
                SlotAuthValidator.validateSlotSignIn(null, 1, slotPlayerIds));
        assertEquals("invalid player account!",
                SlotAuthValidator.validateSlotSignIn(unpersisted, 1, slotPlayerIds));
    }

    @Test
    @DisplayName("Logged-in host cannot sign into Slots 2-4 a second time")
    void hostSigningIntoSecondarySlot_returnsHostDuplicateError() {
        Player host = createRegisteredPlayer(10, "alice", "Alice");
        SessionManager.login(host);

        Integer[] slotPlayerIds = {10, null, null, null};

        String error = SlotAuthValidator.validateSlotSignIn(host, 2, slotPlayerIds);

        assertEquals("host is already signed in at slot 1!", error);
    }

    @Test
    @DisplayName("Registered friend cannot occupy two non-host slots in the same match")
    void duplicateFriendAcrossSlots_returnsDuplicateMatchError() {
        Player host = createRegisteredPlayer(1, "alice", "Alice");
        SessionManager.login(host);

        Player bob = createRegisteredPlayer(2, "bob", "Bob");
        Integer[] slotPlayerIds = {1, 2, null, null};

        String error = SlotAuthValidator.validateSlotSignIn(bob, 3, slotPlayerIds);

        assertEquals("that player is already in this match!", error);
    }

    @Test
    @DisplayName("Re-authenticating the same player on their own slot is permitted")
    void samePlayerOnSameTargetSlot_returnsNull() {
        Player bob = createRegisteredPlayer(2, "bob", "Bob");
        Integer[] slotPlayerIds = {1, 2, null, null};

        String error = SlotAuthValidator.validateSlotSignIn(bob, 1, slotPlayerIds);

        assertNull(error);
    }

    @Test
    @DisplayName("Slot 1 sign-in works when setup was opened in all-guest mode")
    void slotZeroSignInWhenNoHostLoggedIn_returnsNull() {
        Player alice = createRegisteredPlayer(1, "alice", "Alice");
        Integer[] slotPlayerIds = {null, null, null, null};

        String error = SlotAuthValidator.validateSlotSignIn(alice, 0, slotPlayerIds);

        assertNull(error);
    }

    @Test
    @DisplayName("All validation error messages contain only PixelFont-supported characters")
    void errorMessages_areLowercasePixelFontSafe() {
        Player host = createRegisteredPlayer(1, "alice", "Alice");
        Player bob = createRegisteredPlayer(2, "bob", "Bob");
        SessionManager.login(host);
        Integer[] slotPlayerIds = {1, 2, null, null};

        String[] messages = {
                SlotAuthValidator.validateSlotSignIn(null, 1, slotPlayerIds),
                SlotAuthValidator.validateSlotSignIn(host, 2, slotPlayerIds),
                SlotAuthValidator.validateSlotSignIn(bob, 3, slotPlayerIds)
        };

        for (String msg : messages) {
            assertNotNull(msg);
            assertTrue(msg.matches("[a-z0-9 .,!?]+"),
                    "Unsupported PixelFont character in message: " + msg);
        }
    }
}