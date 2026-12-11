/**
 * @file MetadataSession.java
 * @module pocket-files-core
 * @description Metadata operations scoped to a single read or transaction.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;

import java.util.Optional;
import java.util.UUID;

/**
 * Metadata operations bound to one managed read or transaction. A session must
 * never be retained beyond its callback.
 *
 * @see MetadataStore
 */
public interface MetadataSession {

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Finds reusable content or a pending purge that still reserves its identity.
	 */
	Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) throws MetadataException;

	/**
	 * Looks up physical metadata by its internal ID, without opening the content.
	 */
	Optional<PhysicalFileMetadata> findPhysicalById(long id) throws MetadataException;

	/**
	 * Inserts a physical metadata record and returns its assigned identity.
	 */
	PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws MetadataException;

	/**
	 * Marks retained physical content active and clears the orphaned timestamp.
	 */
	PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException;

	/**
	 * Marks physical content unreferenced while retaining its bytes for recovery or restore.
	 */
	PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException;

	/**
	 * Atomically moves an orphan without active usages to PURGING; rejects a stale claim.
	 */
	PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException;

	/**
	 * Moves PURGING to DELETED after removing bytes, or returns the existing DELETED record.
	 */
	PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException;

	/**
	 * Finds the usage record by its public UUID, including inactive records.
	 */
	Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws MetadataException;

	/**
	 * Inserts a new usage pointing to existing physical metadata.
	 */
	FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws MetadataException;

	/**
	 * Restores the usage to active state and clears its deletion timestamp.
	 */
	FileUsageMetadata markUsageActive(long id) throws MetadataException;

	/**
	 * Marks the logical usage deleted without deleting the physical bytes.
	 */
	FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException;

	/**
	 * Counts active references to the physical record to support orphaning and purge decisions.
	 */
	long countActiveUsages(long physicalFileId) throws MetadataException;
}
