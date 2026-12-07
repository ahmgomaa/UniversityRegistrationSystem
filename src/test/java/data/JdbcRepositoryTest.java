package data;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class JdbcRepositoryTest {

    /** A repository whose load() only counts calls; it never touches the connection. */
    private static final class CountingRepository extends JdbcRepository<String> {

        private int loads;
        private final ArrayList<String> rows = new ArrayList<String>();

        CountingRepository(Connection connection) {
            super(connection);
            rows.add("row");
        }

        @Override
        protected ArrayList<String> load() {
            loads++;
            return rows;
        }
    }

    private static Connection unusedConnection() {
        return (Connection) Proxy.newProxyInstance(
                JdbcRepositoryTest.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    throw new UnsupportedOperationException(
                            "The connection must not be used by this test");
                });
    }

    @Test
    void loadsOnlyOnFirstAccess() {
        CountingRepository repository = new CountingRepository(unusedConnection());

        assertEquals(0, repository.loads, "nothing is loaded when the repository is created");

        ArrayList<String> first = repository.findAll();
        repository.findAll();

        assertEquals(1, repository.loads, "the table is read once and then cached");
        assertSame(first, repository.findAll(), "every access returns the cached list");
    }

    @Test
    void reloadForcesTheNextAccessToLoadAgain() {
        CountingRepository repository = new CountingRepository(unusedConnection());

        repository.findAll();
        repository.reload();
        repository.findAll();

        assertEquals(2, repository.loads);
    }
}
