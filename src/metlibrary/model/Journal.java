package metlibrary.model;

import java.math.BigDecimal;

/**
 * A journal in the library catalogue. A journal has an editor and an ISSN.
 */
public class Journal extends LibraryItem {

    /** Fine for each day a journal is returned late (higher, because journals are in demand). */
    public static final BigDecimal DAILY_FINE = new BigDecimal("0.50");

    private String editor;
    private String issn;

    /**
     * Creates a new journal.
     *
     * @param itemId unique ID of the journal
     * @param title  title of the journal
     * @param editor editor of the journal
     * @param issn   ISSN of the journal, e.g. 2049-7318
     */
    public Journal(String itemId, String title, String editor, String issn) {
        super(itemId, title);   // let LibraryItem set the shared fields
        setEditor(editor);
        setIssn(issn);
    }

    /**
     * Returns the editor of the journal.
     *
     * @return the editor
     */
    @Override
    public String getCreator() {
        return editor;
    }

    /**
     * Returns the ISSN of the journal.
     *
     * @return the ISSN in the form NNNN-NNNN
     */
    @Override
    public String getStandardNumber() {
        return issn;
    }

    /**
     * Returns the type of the item.
     *
     * @return "Journal"
     */
    @Override
    public String getType() {
        return "Journal";
    }

    /**
     * Returns the fine per day for a late journal.
     *
     * @return 0.50
     */
    @Override
    public BigDecimal getDailyFineRate() {
        return DAILY_FINE;
    }

    /**
     * Changes the editor of the journal.
     *
     * @param editor the new editor
     * @throws IllegalArgumentException if the editor is empty
     */
    public final void setEditor(String editor) {
        if (editor == null || editor.isBlank()) {
            throw new IllegalArgumentException("Editor cannot be empty.");
        }
        this.editor = editor.trim();
    }

    /**
     * Changes the ISSN of the journal. It is stored in the form NNNN-NNNN.
     *
     * @param issn the new ISSN
     * @throws IllegalArgumentException if the ISSN is not valid (the message says why)
     */
    public final void setIssn(String issn) {
        this.issn = checkIssn(issn);
    }

    /**
     * Checks an ISSN and explains what is wrong if it is not valid.
     *
     * @param issn the ISSN as typed by the user (hyphen allowed)
     * @return the ISSN in the form NNNN-NNNN
     * @throws IllegalArgumentException with a message that explains the problem
     */
    public static String checkIssn(String issn) {
        if (issn == null || issn.isBlank()) {
            throw new IllegalArgumentException("ISSN cannot be empty.");
        }
        String digits = issn.replace("-", "").replace(" ", "").toUpperCase();
        if (digits.length() != 8) {
            throw new IllegalArgumentException("An ISSN has 8 characters (e.g. 2049-7318); you typed "
                    + digits.length() + ".");
        }

        // The first 7 digits are weighted 8,7,6...2
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            if (!Character.isDigit(digits.charAt(i))) {
                throw new IllegalArgumentException("The first 7 characters of an ISSN must be digits.");
            }
            sum += (digits.charAt(i) - '0') * (8 - i);
        }
        char last = digits.charAt(7);
        if (!Character.isDigit(last) && last != 'X') {
            throw new IllegalArgumentException("The last character of an ISSN must be a digit or X.");
        }
        int expected = (11 - sum % 11) % 11;
        String expectedText = expected == 10 ? "X" : String.valueOf(expected);
        String formatted = digits.substring(0, 4) + "-" + digits.substring(4);
        if (!expectedText.equals(String.valueOf(last))) {
            throw new IllegalArgumentException("Wrong check digit: for an ISSN starting " + formatted.substring(0, 8)
                    + " the last character must be " + expectedText + ", not " + last
                    + ". Please check for a typing mistake.");
        }
        return formatted;
    }
}