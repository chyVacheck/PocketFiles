package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;
import com.chyvacheck.pocketfiles.storage.StorageInitializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConnectionFactoryTest {

	@TempDir
	Path tempDir;

	@Test
	void shouldThrowExceptionWhenDatabasePathIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new DatabaseConnectionFactory(null));

		// Assert
		assertEquals("databasePath must not be null", exception.getMessage());
	}

	@Test
	void shouldCreateConnection() throws IOException, SQLException {
		// Arrange
		StorageDirectories storageDirectories = this.createInitializedStorageDirectories();
		DatabaseConnectionFactory databaseConnectionFactory = new DatabaseConnectionFactory(storageDirectories.getDatabasePath());

		// Act
		try (Connection connection = databaseConnectionFactory.createConnection()) {
			// Assert
			assertFalse(connection.isClosed());
			try (var statement = connection.createStatement();
					var result = statement.executeQuery("PRAGMA foreign_keys")) {
				assertTrue(result.next());
				assertEquals(1, result.getInt(1));
			}
		}
	}

	@Test
	void closesConnectionAndKeepsTheOriginalFailureWhenConfigurationFails() {
		var initializationFailure = new SQLException("Cannot create statement");
		var closeFailure = new SQLException("Cannot close connection");
		var closeAttempted = new AtomicBoolean();
		var connection = (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
				new Class<?>[]{Connection.class}, (proxy, method, args) -> {
					switch (method.getName()) {
						case "createStatement": throw initializationFailure;
						case "close":
							closeAttempted.set(true);
							throw closeFailure;
						default: throw new AssertionError(method.getName());
					}
				});

		var failure = assertThrows(SQLException.class,
				() -> DatabaseConnectionFactory.configureConnection(connection));
		assertTrue(closeAttempted.get());
		assertSame(initializationFailure, failure);
		assertEquals(1, failure.getSuppressed().length);
		assertSame(closeFailure, failure.getSuppressed()[0]);
	}

	@Test
	void shouldCreateDatabaseFile() throws IOException, SQLException {
		// Arrange
		StorageDirectories storageDirectories = this.createInitializedStorageDirectories();
		DatabaseConnectionFactory databaseConnectionFactory = new DatabaseConnectionFactory(storageDirectories.getDatabasePath());

		assertFalse(Files.exists(storageDirectories.getDatabasePath()));

		// Act
		try (Connection connection = databaseConnectionFactory.createConnection()) {
			assertFalse(connection.isClosed());
		}

		// Assert
		assertTrue(Files.exists(storageDirectories.getDatabasePath()));
		assertTrue(Files.isRegularFile(storageDirectories.getDatabasePath()));
	}

	private StorageDirectories createInitializedStorageDirectories() throws IOException {
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(this.tempDir.resolve("pocket-files"))
				.build();

		StorageDirectories storageDirectories = new StorageDirectories(config);

		StorageInitializer storageInitializer = new StorageInitializer(storageDirectories);
		storageInitializer.initialize();

		return storageDirectories;
	}
}
