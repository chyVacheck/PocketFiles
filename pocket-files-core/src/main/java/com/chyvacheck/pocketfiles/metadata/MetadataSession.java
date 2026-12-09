package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;

import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;

/**
 * Metadata operations bound to one managed read or transaction. A session must
 * never be retained beyond its callback.
 */
public interface MetadataSession {

	Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) throws SQLException;

	Optional<PhysicalFileMetadata> findPhysicalById(long id) throws SQLException;

	PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws SQLException;

	PhysicalFileMetadata markPhysicalActive(long id, long at) throws SQLException;

	PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws SQLException;

	PhysicalFileMetadata markPhysicalDeleted(long id, long at) throws SQLException;

	Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws SQLException;

	FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws SQLException;

	FileUsageMetadata markUsageActive(long id) throws SQLException;

	FileUsageMetadata markUsageDeleted(long id, long at) throws SQLException;

	long countActiveUsages(long physicalFileId) throws SQLException;
}
