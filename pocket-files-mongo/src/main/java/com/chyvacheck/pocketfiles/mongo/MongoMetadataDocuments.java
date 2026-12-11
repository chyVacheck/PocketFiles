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

/**
 * Encodes and decodes the MongoDB metadata schema without exposing BSON to Core.
 */
final class MongoMetadataDocuments {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Stable BSON keys shared by readers, writers, filters and indexes.
	 */
	static final String ID = "_id";
	static final String UUID_KEY = "ui";
	static final String ORIGINAL_NAME = "on";
	static final String RELATIVE_PATH = "rp";
	static final String MIME_TYPE = "mt";
	static final String EXTENSION = "ex";
	static final String SIZE_BYTES = "sz";
	static final String SHA256 = "sh";
	static final String STATUS = "st";
	static final String CREATED_AT = "ca";
	static final String STATUS_CHANGED_AT = "sca";
	static final String DELETED_AT = "da";
	static final String PHYSICAL_FILE_ID = "pf";
	static final String USAGE_TYPE = "ut";
	static final String OWNER_TYPE = "ot";
	static final String OWNER_ID = "oi";
	static final String DISPLAY_NAME = "dn";
	static final String METADATA_JSON = "mj";
	static final String COUNTER_VALUE = "v";
	static final String SCHEMA_VERSION_KEY = "v";

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents construction of this utility class.
	 */
	private MongoMetadataDocuments() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Encodes a public UUID using the compact representation of the metadata schema.
	 */
	static Binary uuid(UUID value) {
		var encoded = new BsonBinary(value, UuidRepresentation.STANDARD);
		return new Binary(encoded.getType(), encoded.getData());
	}

	/**
	 * Encodes physical-file fields, omitting optional values that are absent.
	 */
	static Document physical(long id, PhysicalFileMetadata value) {
		var doc = new Document(ID, id).append(UUID_KEY, uuid(value.uuid()))
				.append(ORIGINAL_NAME, value.originalName()).append(RELATIVE_PATH, value.relativePath())
				.append(SIZE_BYTES, value.sizeBytes()).append(SHA256, value.sha256())
				.append(STATUS, value.status().getCode()).append(CREATED_AT, new Date(value.createdAt()))
				.append(STATUS_CHANGED_AT, new Date(value.statusChangedAt()));
		appendIfPresent(doc, MIME_TYPE, value.mimeType());
		appendIfPresent(doc, EXTENSION, value.extension());
		appendIfPresent(doc, DELETED_AT, date(value.deletedAt()));
		return doc;
	}

	/**
	 * Reconstructs physical-file metadata from the stored field names and types.
	 */
	static PhysicalFileMetadata physical(Document doc) {
		return PhysicalFileMetadata.at(
				doc.getLong(ID),
				readUuid(doc),
				doc.getString(ORIGINAL_NAME),
				doc.getString(RELATIVE_PATH),
				doc.getString(MIME_TYPE),
				doc.getString(EXTENSION),
				doc.getLong(SIZE_BYTES),
				doc.getString(SHA256),
				PhysicalFileStatus.fromCode(doc.getInteger(STATUS)),
				doc.getDate(CREATED_AT).getTime(),
				doc.getDate(STATUS_CHANGED_AT).getTime(),
				millis(doc.getDate(DELETED_AT)));
	}

	/**
	 * Encodes a logical usage and its physical-file reference.
	 */
	static Document usage(long id, FileUsageMetadata value) {
		var doc = new Document(ID, id).append(UUID_KEY, uuid(value.uuid()))
				.append(PHYSICAL_FILE_ID, value.physicalFileId()).append(USAGE_TYPE, value.usageType())
				.append(STATUS, value.status().getCode()).append(CREATED_AT, new Date(value.createdAt()));
		appendIfPresent(doc, OWNER_TYPE, value.ownerType());
		appendIfPresent(doc, OWNER_ID, value.ownerId());
		appendIfPresent(doc, DISPLAY_NAME, value.displayName());
		appendIfPresent(doc, METADATA_JSON, value.metadataJson());
		appendIfPresent(doc, DELETED_AT, date(value.deletedAt()));
		return doc;
	}

	/**
	 * Omits absent optional BSON fields instead of persisting an explicit null.
	 */
	private static void appendIfPresent(Document doc, String key, Object value) {
		if (value != null)
			doc.append(key, value);
	}

	/**
	 * Reconstructs a logical usage and its lifecycle state from BSON.
	 */
	static FileUsageMetadata usage(Document doc) {
		return FileUsageMetadata.at(
				doc.getLong(ID),
				readUuid(doc),
				doc.getLong(PHYSICAL_FILE_ID),
				doc.getString(USAGE_TYPE),
				doc.getString(OWNER_TYPE),
				doc.getString(OWNER_ID),
				doc.getString(DISPLAY_NAME),
				doc.getString(METADATA_JSON),
				FileUsageStatus.fromCode(doc.getInteger(STATUS)),
				doc.getDate(CREATED_AT).getTime(),
				millis(doc.getDate(DELETED_AT)));
	}

	/**
	 * Decodes the public UUID from the metadata document.
	 */
	private static UUID readUuid(Document doc) {
		Object value = doc.get(UUID_KEY);
		if (value instanceof UUID uuid)
			return uuid;
		var binary = (Binary) value;
		return new BsonBinary(binary.getType(), binary.getData()).asUuid();
	}

	/**
	 * Converts epoch milliseconds to BSON-compatible date form.
	 */
	private static Date date(Long value) {
		return value == null ? null : new Date(value);
	}

	/**
	 * Converts a stored date back to epoch milliseconds for the domain model.
	 */
	private static Long millis(Date value) {
		return value == null ? null : value.getTime();
	}
}
