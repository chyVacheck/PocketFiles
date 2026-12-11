/**
 * @file FileUsageRepository.java
 * @module pocket-files-sqlite
 * @description Reads and writes logical file usage records in SQLite.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;

/**
 * Provides JDBC operations for storing and retrieving logical file usage
 * metadata.
 *
 * <p>
 * This repository works with records from the {@code file_usages} table and
 * maps them to {@link FileUsageMetadata} instances.
 *
 * <p>
 * The repository does not create, commit, roll back or close database
 * connections. Connection and transaction lifecycle management remains the
 * responsibility of the caller.
 */
public final class FileUsageRepository {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * SQL statement to insert a file usage metadata into the database.
	 */
	private static final String INSERT_SQL = """
			INSERT INTO file_usages (
			    uuid,
			    physical_file_id,
			    usage_type,
			    owner_type,
			    owner_id,
			    display_name,
			    metadata_json,
			    status,
			    created_at,
			    deleted_at
			) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
			""";

	/**
	 * SQL statement to find a file usage metadata by ID.
	 */
	private static final String FIND_BY_ID_SQL = """
			SELECT
			    id,
			    uuid,
			    physical_file_id,
			    usage_type,
			    owner_type,
			    owner_id,
			    display_name,
			    metadata_json,
			    status,
			    created_at,
			    deleted_at
			FROM file_usages
			WHERE id = ?
			""";

	/**
	 * SQL statement to find a file usage metadata by UUID.
	 */
	private static final String FIND_BY_UUID_SQL = """
			SELECT
			    id,
			    uuid,
			    physical_file_id,
			    usage_type,
			    owner_type,
			    owner_id,
			    display_name,
			    metadata_json,
			    status,
			    created_at,
			    deleted_at
			FROM file_usages
			WHERE uuid = ?
			""";

	/**
	 * SQL statement to mark a file usage metadata as deleted.
	 */
	private static final String MARK_DELETED_SQL = """
			UPDATE file_usages
			SET
				status = ?,
				deleted_at = ?
			WHERE id = ?
			""";

	/**
	 * SQL statement to mark a file usage metadata as active.
	 */
	private static final String MARK_ACTIVE_SQL = """
			UPDATE file_usages
			SET
				status = ?,
				deleted_at = NULL
			WHERE id = ?
			""";

	/**
	 * SQL statement to count active file usage metadata by physical file ID.
	 */
	private static final String COUNT_ACTIVE_BY_PHYSICAL_FILE_ID_SQL = """
			SELECT COUNT(*)
			FROM file_usages
			WHERE physical_file_id = ?
			  AND status = ?
			""";

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a stateless file usage repository.
	 */
	public FileUsageRepository() {
	}

	// ? methods

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Inserts a file usage metadata record into the database.
	 *
	 * <p>
	 * The returned instance contains the database identifier generated during
	 * insertion.
	 *
	 * @param connection the database connection to use
	 * @param metadata   the file usage metadata to insert
	 * @return the inserted metadata containing its generated database identifier
	 * @throws NullPointerException if {@code connection} or {@code metadata} is
	 *                              {@code null}
	 * @throws SQLException         if the record cannot be inserted or its
	 *                              generated
	 *                              identifier cannot be retrieved
	 */
	public FileUsageMetadata insert(Connection connection, FileUsageMetadata metadata) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");
		Objects.requireNonNull(metadata, "metadata must not be null");

		try (PreparedStatement statement = connection.prepareStatement(
				INSERT_SQL,
				Statement.RETURN_GENERATED_KEYS)) {

			statement.setString(1, metadata.uuid().toString());
			statement.setLong(2, metadata.physicalFileId());
			statement.setString(3, metadata.usageType());

			statement.setString(4, metadata.ownerType());
			statement.setString(5, metadata.ownerId());

			statement.setString(6, metadata.displayName());
			statement.setString(7, metadata.metadataJson());

			statement.setInt(8, metadata.status().getCode());
			statement.setLong(9, metadata.createdAt());
			JdbcValueUtils.setLongOrNull(statement, 10, metadata.deletedAt());

			statement.executeUpdate();

			try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
				if (!generatedKeys.next()) {
					throw new SQLException("Failed to retrieve generated file usage id");
				}

				long id = generatedKeys.getLong(1);

				return FileUsageMetadata.at(
						id,
						metadata.uuid(),
						metadata.physicalFileId(),
						metadata.usageType(),
						metadata.ownerType(),
						metadata.ownerId(),
						metadata.displayName(),
						metadata.metadataJson(),
						metadata.status(),
						metadata.createdAt(),
						metadata.deletedAt());
			}

		}

	}

	/**
	 * Finds file usage metadata by its database identifier.
	 *
	 * @param connection the database connection to use
	 * @param id         the database identifier to find
	 * @return the matching metadata, or an empty optional when no record exists
	 * @throws NullPointerException     if {@code connection} is {@code null}
	 * @throws IllegalArgumentException if {@code id} is not positive
	 * @throws SQLException             if the query cannot be executed
	 */
	public Optional<FileUsageMetadata> findById(Connection connection, long id) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");

		if (id <= 0) {
			throw new IllegalArgumentException("id must be positive");
		}

		try (PreparedStatement statement = connection.prepareStatement(FIND_BY_ID_SQL)) {
			statement.setLong(1, id);

			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					return Optional.empty();
				}

				return Optional.of(this.mapRow(resultSet));
			}
		}
	}

	/**
	 * Finds file usage metadata by its public UUID.
	 *
	 * @param connection the database connection to use
	 * @param uuid       the public UUID to find
	 * @return the matching metadata, or an empty optional when no record exists
	 * @throws NullPointerException if {@code connection} or {@code uuid} is
	 *                              {@code null}
	 * @throws SQLException         if the query cannot be executed
	 */
	public Optional<FileUsageMetadata> findByUuid(Connection connection, UUID uuid) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");
		Objects.requireNonNull(uuid, "uuid must not be null");

		try (PreparedStatement statement = connection.prepareStatement(FIND_BY_UUID_SQL)) {
			statement.setString(1, uuid.toString());

			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					return Optional.empty();
				}

				return Optional.of(this.mapRow(resultSet));
			}
		}
	}

	/**
	 * Marks file usage metadata as logically deleted.
	 *
	 * <p>
	 * The status is changed to {@link FileUsageStatus#DELETED}, and the supplied
	 * deletion timestamp is stored in the record.
	 *
	 * @param connection the database connection to use
	 * @param id         the database identifier of the file usage
	 * @param deletedAt  the deletion timestamp in milliseconds since the Unix epoch
	 * @return the updated file usage metadata
	 * @throws NullPointerException     if {@code connection} is {@code null}
	 * @throws IllegalArgumentException if {@code id} is not positive or
	 *                                  {@code deletedAt} is negative
	 * @throws SQLException             if the update fails or the updated record
	 *                                  cannot be
	 *                                  found
	 */
	public FileUsageMetadata markDeleted(Connection connection, long id, long deletedAt) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");

		if (id <= 0) {
			throw new IllegalArgumentException("id must be positive");
		}

		if (deletedAt < 0) {
			throw new IllegalArgumentException("deletedAt must not be negative");
		}

		try (PreparedStatement statement = connection.prepareStatement(MARK_DELETED_SQL)) {
			statement.setInt(1, FileUsageStatus.DELETED.getCode());
			statement.setLong(2, deletedAt);
			statement.setLong(3, id);

			statement.executeUpdate();
		}

		return this.findById(connection, id)
				.orElseThrow(() -> new SQLException("Failed to find deleted file usage: " + id));
	}

	/**
	 * Restores logically deleted file usage metadata to the active state.
	 *
	 * <p>
	 * The status is changed to {@link FileUsageStatus#ACTIVE}, and the deletion
	 * timestamp is cleared.
	 *
	 * @param connection the database connection to use
	 * @param id         the database identifier of the file usage
	 * @return the updated file usage metadata
	 * @throws NullPointerException     if {@code connection} is {@code null}
	 * @throws IllegalArgumentException if {@code id} is not positive
	 * @throws SQLException             if the update fails or the updated record
	 *                                  cannot be
	 *                                  found
	 */
	public FileUsageMetadata markActive(Connection connection, long id) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");

		if (id <= 0) {
			throw new IllegalArgumentException("id must be positive");
		}

		// Mark the file usage metadata as active
		try (PreparedStatement statement = connection.prepareStatement(MARK_ACTIVE_SQL)) {
			statement.setInt(1, FileUsageStatus.ACTIVE.getCode());
			statement.setLong(2, id);

			statement.executeUpdate();
		}

		// Return the updated file usage metadata
		return this.findById(connection, id)
				.orElseThrow(() -> new SQLException("Failed to find active file usage: " + id));
	}

	/**
	 * Counts active file usages associated with a physical file.
	 *
	 * @param connection     the database connection to use
	 * @param physicalFileId the database identifier of the physical file
	 * @return the number of active file usages associated with the physical file
	 * @throws NullPointerException     if {@code connection} is {@code null}
	 * @throws IllegalArgumentException if {@code physicalFileId} is not positive
	 * @throws SQLException             if the query cannot be executed
	 */
	public long countActiveByPhysicalFileId(Connection connection, long physicalFileId) throws SQLException {
		Objects.requireNonNull(connection, "connection must not be null");

		if (physicalFileId <= 0) {
			throw new IllegalArgumentException("physicalFileId must be positive");
		}

		try (PreparedStatement statement = connection.prepareStatement(COUNT_ACTIVE_BY_PHYSICAL_FILE_ID_SQL)) {
			statement.setLong(1, physicalFileId);
			statement.setInt(2, FileUsageStatus.ACTIVE.getCode());

			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					return 0L;
				}

				return resultSet.getLong(1);
			}
		}
	}

	// ? helpers

	/**
	 * Maps the current result set row to file usage metadata.
	 *
	 * @param resultSet result set positioned on a valid row
	 * @return mapped file usage metadata
	 * @throws SQLException if a column cannot be read
	 */
	private FileUsageMetadata mapRow(ResultSet resultSet) throws SQLException {
		return FileUsageMetadata.at(
				resultSet.getLong("id"),
				UUID.fromString(resultSet.getString("uuid")),
				resultSet.getLong("physical_file_id"),
				resultSet.getString("usage_type"),
				resultSet.getString("owner_type"),
				resultSet.getString("owner_id"),
				resultSet.getString("display_name"),
				resultSet.getString("metadata_json"),
				FileUsageStatus.fromCode(resultSet.getInt("status")),
				resultSet.getLong("created_at"),
				JdbcValueUtils.getLongOrNull(resultSet, "deleted_at"));
	}

}
