package metlibrary.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import metlibrary.TestData;
import metlibrary.model.Librarian;
import metlibrary.model.StudentMember;
import metlibrary.model.User;

/**
 * Tests for logging in and for the protection against password guessing (brute force).
 */
public class AuthServiceTest {

    /** A new empty folder for every test. */
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private AuthService auth;
    private MemberService members;
    private Librarian librarian;
    private StudentMember maria;

    /** Creates one librarian and one student before every test. */
    @Before
    public void setUp() {
        LibraryServices services = TestData.emptyServices(folder.getRoot().toPath());
        auth = services.getAuth();
        members = services.getMembers();
        librarian = TestData.addLibrarian(services.getRepository());
        maria = TestData.addStudent(services.getRepository(), "maria.k");
    }

    private User login(String username, String password) {
        return auth.login(username, password.toCharArray());
    }

    private void wrongPasswords(String username, int times) {
        for (int i = 0; i < times; i++) {
            assertThrows(SecurityException.class, () -> login(username, "Wrong#123"));
        }
    }

    /** The right password logs the user in. */
    @Test
    public void correctPasswordLogsIn() {
        assertEquals(maria, login("maria.k", TestData.PASSWORD));
        assertEquals(librarian, login("LIBRARIAN", TestData.PASSWORD));   // username is not case-sensitive
    }

    /** A wrong password and an unknown username give the same message (no username enumeration). */
    @Test
    public void wrongLoginsGiveTheSameMessage() {
        SecurityException wrongPassword = assertThrows(SecurityException.class, () -> login("maria.k", "nope"));
        SecurityException unknownUser = assertThrows(SecurityException.class, () -> login("nobody", "nope"));
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    /** The password array is wiped after use, so the password does not stay in memory. */
    @Test
    public void passwordIsWipedAfterLogin() {
        char[] password = TestData.PASSWORD.toCharArray();
        auth.login("maria.k", password);
        for (char c : password) {
            assertEquals('\0', c);
        }
    }

    /** Boundary: 4 wrong passwords do not block the account. */
    @Test
    public void fourWrongPasswordsDoNotBlock() {
        wrongPasswords("maria.k", 4);
        assertFalse(maria.isBlocked());
        assertEquals(maria, login("maria.k", TestData.PASSWORD));
    }

    /** 5 wrong passwords block a student; then even the right password is refused, with the reason. */
    @Test
    public void fiveWrongPasswordsBlockAStudent() {
        wrongPasswords("maria.k", 5);
        assertTrue(maria.isBlocked());
        assertEquals(AuthService.AUTO_BLOCK_REASON, maria.getBlockReason());
        SecurityException e = assertThrows(SecurityException.class, () -> login("maria.k", TestData.PASSWORD));
        assertTrue(e.getMessage().contains("blocked"));
    }

    /** A blocked account keeps its first reason; more wrong passwords change nothing. */
    @Test
    public void existingBanReasonIsKept() {
        members.banMember(librarian, maria.getUserId(), "bad behaviour");
        wrongPasswords("maria.k", 6);
        assertEquals("Banned by librarian: bad behaviour", maria.getBlockReason());
    }

    /** A librarian is only locked for a short time, so the library never loses all its librarians. */
    @Test
    public void librarianIsLockedOnlyForAShortTime() {
        wrongPasswords("librarian", 5);
        SecurityException e = assertThrows(SecurityException.class, () -> login("librarian", TestData.PASSWORD));
        assertTrue(e.getMessage().contains("try again after"));
        assertFalse(librarian.isBlocked());   // not blocked for ever
    }

    /** A successful login resets the counter of wrong passwords. */
    @Test
    public void successfulLoginResetsTheCounter() {
        wrongPasswords("maria.k", 4);
        login("maria.k", TestData.PASSWORD);
        wrongPasswords("maria.k", 4);
        assertFalse(maria.isBlocked());
    }

    /** After an unban the student can log in again. */
    @Test
    public void unbannedStudentCanLogInAgain() {
        wrongPasswords("maria.k", 5);
        members.unbanMember(librarian, maria.getUserId());
        assertEquals(maria, login("maria.k", TestData.PASSWORD));
    }
}
