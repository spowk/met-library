package metlibrary.service;

import java.util.ArrayList;
import java.util.List;

import metlibrary.model.Book;
import metlibrary.model.Journal;
import metlibrary.model.LibraryItem;
import metlibrary.model.User;

/**
 * Rules for managing and searching the library catalogue.
 */
public class CatalogueService {

    /** The fields a user can search by. */
    public enum SearchBy {
        /** Search in the title. */
        TITLE,
        /** Search in the author (books) or the editor (journals). */
        AUTHOR_OR_EDITOR,
        /** Search in the item ID. */
        ITEM_ID
    }

    private final LibraryRepository repository;

    /**
     * Creates the service.
     *
     * @param repository the shared data store
     */
    public CatalogueService(LibraryRepository repository) {
        this.repository = repository;
    }

    /**
     * Adds a new book. Only librarians can do this.
     *
     * @param actor  the logged-in user
     * @param title  title
     * @param author author
     * @param isbn   ISBN
     * @return the new book
     */
    public Book addBook(User actor, String title, String author, String isbn) {
        requireLibrarian(actor);
        synchronized (repository) {
            Book book = new Book(repository.nextItemId("B"), title, author, isbn);
            repository.addItem(book);
            return book;
        }
    }

    /**
     * Adds a new journal. Only librarians can do this.
     *
     * @param actor  the logged-in user
     * @param title  title
     * @param editor editor
     * @param issn   ISSN
     * @return the new journal
     */
    public Journal addJournal(User actor, String title, String editor, String issn) {
        requireLibrarian(actor);
        synchronized (repository) {
            Journal journal = new Journal(repository.nextItemId("J"), title, editor, issn);
            repository.addItem(journal);
            return journal;
        }
    }

    /**
     * Changes the details of an existing item. All values are checked first,
     * so nothing changes if one of them is wrong.
     *
     * @param actor          the logged-in user
     * @param itemId         ID of the item to edit
     * @param title          new title
     * @param creator        new author (book) or editor (journal)
     * @param standardNumber new ISBN (book) or ISSN (journal)
     */
    public void editItem(User actor, String itemId, String title, String creator, String standardNumber) {
        requireLibrarian(actor);
        synchronized (repository) {
            LibraryItem item = requireItem(itemId);
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException("Title cannot be empty.");
            }
            if (creator == null || creator.isBlank()) {
                throw new IllegalArgumentException((item instanceof Book ? "Author" : "Editor") + " cannot be empty.");
            }
            if (item instanceof Book) {
                Book.checkIsbn(standardNumber);
            } else if (item instanceof Journal) {
                Journal.checkIssn(standardNumber);
            }

            // Everything is valid, so now make the changes
            item.setTitle(title);
            if (item instanceof Book book) {
                book.setAuthor(creator);
                book.setIsbn(standardNumber);
            } else if (item instanceof Journal journal) {
                journal.setEditor(creator);
                journal.setIssn(standardNumber);
            }
        }
    }

    /**
     * Removes an item. An item that is on loan cannot be removed.
     *
     * @param actor  the logged-in user
     * @param itemId ID of the item to remove
     */
    public void removeItem(User actor, String itemId) {
        requireLibrarian(actor);
        synchronized (repository) {
            LibraryItem item = requireItem(itemId);
            if (!item.isAvailable()) {
                throw new IllegalStateException("'" + item.getTitle() + "' is on loan and cannot be removed.");
            }
            repository.removeItem(itemId);
        }
    }

    /**
     * Marks an item as unavailable (e.g. damaged) or available again.
     *
     * @param actor       the logged-in user
     * @param itemId      ID of the item
     * @param unavailable true to make it unavailable, false to make it available again
     */
    public void setUnavailable(User actor, String itemId, boolean unavailable) {
        requireLibrarian(actor);
        synchronized (repository) {
            requireItem(itemId).setOutOfService(unavailable);
        }
    }

    /**
     * Searches the catalogue. Both librarians and students can search.
     * The search is not case-sensitive and matches part of the text.
     *
     * @param searchBy which field to search in
     * @param keyword  the text to look for (empty = show everything)
     * @return the matching items
     */
    public List<LibraryItem> search(SearchBy searchBy, String keyword) {
        String text = keyword == null ? "" : keyword.trim().toLowerCase();
        List<LibraryItem> results = new ArrayList<>();
        for (LibraryItem item : repository.getAllItems()) {
            String value = switch (searchBy) {
                case TITLE -> item.getTitle();
                case AUTHOR_OR_EDITOR -> item.getCreator();
                case ITEM_ID -> item.getItemId();
            };
            if (value.toLowerCase().contains(text)) {
                results.add(item);
            }
        }
        return results;
    }

    private LibraryItem requireItem(String itemId) {
        LibraryItem item = repository.findItem(itemId);
        if (item == null) {
            throw new IllegalArgumentException("No item with ID " + itemId + ".");
        }
        return item;
    }

    private void requireLibrarian(User actor) {
        if (actor == null || !actor.canManageLibrary()) {
            throw new SecurityException("Only librarians can manage the catalogue.");
        }
    }
}