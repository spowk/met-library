# Met-Library

A desktop program for a small library, written in Java with Swing. Librarians manage books, journals, members and loans. Students search the catalogue and see their own loans and fines. University project, second year.

![Catalogue window](images/catalogue.png)

## Security

- Passwords are stored only as salted PBKDF2 hashes.
- Five wrong passwords within 10 minutes lock the account.
- Each role sees only its own window, and the services check the role again.

## Design

The windows, the business rules and the data are in separate packages. Shared data goes through one synchronised repository, so two librarians cannot lend the same copy at the same moment. Login and the overdue report run in the background, so the window does not freeze.

![Package diagram](images/packages.png)

## Run it

You need JDK 17 or newer. On Windows, run `build.bat` once and then `run.bat`. The build also runs the 54 automated tests.

The first start creates sample data. All names and accounts in it are invented:

| Role | Username | Password |
| --- | --- | --- |
| Librarian | `librarian` | `Library2026!` |
| Student | `maria.k` | `Student2026!` |

The `lib` folder holds JUnit and Hamcrest, which are used only by the tests.
