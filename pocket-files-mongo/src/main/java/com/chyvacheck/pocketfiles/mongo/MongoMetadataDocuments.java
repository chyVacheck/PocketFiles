/**
 * @file MongoMetadataDocuments.java
 * @module pocket-files-mongo
 * @description Explicit BSON mapping for metadata records.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.mongo;

/**
 * ! java imports
 */
import java.util.Date;
import java.util.UUID;

/**
 * ! lib imports
 */
import org.bson.BsonBinary;
import org.bson.Document;
import org.bson.UuidRepresentation;
import org.bson.types.Binary;

/**
 * ! my imports
 */
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;

final class MongoMetadataDocuments {

	private MongoMetadataDocuments() {
	}

	static Binary uuid(UUID value) {
		var encoded = new BsonBinary(value, UuidRepresentation.STANDARD);
		return new Binary(encoded.getType(), encoded.getData());
	}

	static Document physical(long id, PhysicalFileMetadata value) {
		return new Document("_id", id).append("uuid", uuid(value.uuid()))
				.append("originalName", value.originalName()).append("relativePath", value.relativePath())
				.append("mimeType", value.mimeType()).append("extension", value.extension())
				.append("sizeBytes", value.sizeBytes()).append("sha256", value.sha256())
				.append("status", value.status().getCode()).append("createdAt", new Date(value.createdAt()))
				.append("statusChangedAt", new Date(value.statusChangedAt()))
				.append("deletedAt", date(value.deletedAt()));
	}

	static PhysicalFileMetadata physical(Document doc) {
		return PhysicalFileMetadata.at(doc.getLong("_id"), readUuid(doc),
				doc.getString("originalName"), doc.getString("relativePath"), doc.getString("mimeType"),
				doc.getString("extension"), doc.getLong("sizeBytes"), doc.getString("sha256"),
				PhysicalFileStatus.fromCode(doc.getInteger("status")), doc.getDate("createdAt").getTime(),
				doc.getDate("statusChangedAt").getTime(), millis(doc.getDate("deletedAt")));
	}

	static Document usage(long id, FileUsageMetadata value) {
		return new Document("_id", id).append("uuid", uuid(value.uuid()))
				.append("physicalFileId", value.physicalFileId()).append("usageType", value.usageType())
				.append("ownerType", value.ownerType()).append("ownerId", value.ownerId())
				.append("displayName", value.displayName()).append("metadataJson", value.metadataJson())
				.append("status", value.status().getCode()).append("createdAt", new Date(value.createdAt()))
				.append("deletedAt", date(value.deletedAt()));
	}

	static FileUsageMetadata usage(Document doc) {
		return FileUsageMetadata.at(doc.getLong("_id"), readUuid(doc),
				doc.getLong("physicalFileId"), doc.getString("usageType"), doc.getString("ownerType"),
				doc.getString("ownerId"), doc.getString("displayName"), doc.getString("metadataJson"),
				FileUsageStatus.fromCode(doc.getInteger("status")), doc.getDate("createdAt").getTime(),
				millis(doc.getDate("deletedAt")));
	}

	private static UUID readUuid(Document doc) {
		Object value = doc.get("uuid");
		if (value instanceof UUID uuid) return uuid;
		var binary = (Binary) value;
		return new BsonBinary(binary.getType(), binary.getData()).asUuid();
	}

	private static Date date(Long value) {
		return value == null ? null : new Date(value);
	}

	private static Long millis(Date value) {
		return value == null ? null : value.getTime();
	}
}
