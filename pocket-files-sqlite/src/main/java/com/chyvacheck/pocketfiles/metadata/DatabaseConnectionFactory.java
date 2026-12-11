/**
 * @file DatabaseConnectionFactory.java
 * @module pocket-files-sqlite
 * @description Opens and configures SQLite connections with safe failure cleanup.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata;

import java.nio.file.Path;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Factory responsible for creating JDBC connections to the local SQLite
 * metadata database.
 *
 * <p>
 * The database file is stored inside the PocketFiles base directory as
 * {@code metadata.db}.
 * This class does not create storage directories by itself. The storage
 * directories should be
 * initialized before opening a connection.
 */
public final class DatabaseConnectionFactory {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final String ENABLE_FOREIGN_KEYS_SQL = """
			PRAGMA foreign_keys = ON
			""";

	/**
	 * ? === === === Fields === === ===
	 */

	private final Path databasePath;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a new database connection factory.
	 *
	 * @param databasePath location of the SQLite database file
	 * @throws NullPointerException if {@code databasePath} is null
	 */
	public DatabaseConnectionFactory(Path databasePath) {
		this.databasePath = Objects.requireNonNull(databasePath, "databasePath must not be null");
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Creates a new JDBC connection to the SQLite metadata database.
	 *
	 * <p>
	 * If the database file does not exist, SQLite will create it automatically.
	 * However, the parent directory must already exist.
	 *
	 * <p>
	 * Foreign key checks are enabled for every created connection.
	 *
	 * @return opened JDBC connection
	 * @throws SQLException if the connection cannot be opened or configured
	 */
	public Connection createConnection() throws SQLException {
		String url = "jdbc:sqlite:" + this.databasePath;

		return configureConnection(DriverManager.getConnection(url));
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Closes the connection if configuration fails before ownership reaches the caller.
	 */
	static Connection configureConnection(Connection connection) throws SQLException {
		try {
			enableForeignKeys(connection);
			return connection;
		} catch (SQLException | RuntimeException | Error failure) {
			try {
				connection.close();
			} catch (SQLException | RuntimeException | Error cleanup) {
				if (cleanup != failure)
					failure.addSuppressed(cleanup);
			}
			throw failure;
		}
	}

	/**
	 * Enables SQLite foreign key checks for the given connection.
	 *
	 * <p>
	 * SQLite applies this setting per connection, so it must be enabled each time
	 * a new connection is opened.
	 *
	 * @param connection opened JDBC connection
	 * @throws SQLException if the PRAGMA statement cannot be executed
	 */
	private static void enableForeignKeys(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.executeUpdate(ENABLE_FOREIGN_KEYS_SQL);
		}
	}
}
