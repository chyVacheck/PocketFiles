/**
 * @file Sha256FilePathLayout.java
 * @module pocket-files-core
 * @description Configures directory segments derived from a SHA-256 digest.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Configures a SHA-256-based directory layout for physical files.
 *
 * <p>
 * The layout distributes physical files across directories using consecutive
 * segments of the file's SHA-256 hash. Each configured value defines the
 * number of hexadecimal characters used for one directory level.
 *
 * <p>
 * Examples:
 * <ul>
 * <li>{@code [2, 1]} with hash prefix {@code ab4} produces
 * {@code ab/4/physical-file-uuid.pdf}</li>
 * <li>{@code [2, 2]} with hash prefix {@code ab4f} produces
 * {@code ab/4f/physical-file-uuid.pdf}</li>
 * <li>{@code [2, 2, 1]} with hash prefix {@code ab4f7} produces
 * {@code ab/4f/7/physical-file-uuid.pdf}</li>
 * </ul>
 *
 * <p>
 * Segment lengths are validated when the layout is created. Each segment must
 * contain between one and four SHA-256 characters, and their combined length
 * must not exceed the 64-character hexadecimal SHA-256 representation.
 *
 * <p>
 * This record contains only the layout configuration. The corresponding path
 * strategy is responsible for reading the SHA-256 hash and generating the
 * actual storage-relative path.
 *
 * @param segmentLengths the number of SHA-256 characters used at each
 *                       directory level
 */
public record Sha256FilePathLayout(List<Integer> segmentLengths) implements FilePathLayout {

	/**
	 * ? === === === Static Fields === === ===
	 */

	/**
	 * Number of hexadecimal characters in a SHA-256 hash.
	 */
	private static final int SHA256_HEX_LENGTH = 64;

	/**
	 * Minimum number of hash characters allowed in one directory segment.
	 */
	private static final int MIN_SEGMENT_LENGTH = 1;

	/**
	 * Maximum number of hash characters allowed in one directory segment.
	 *
	 * <p>
	 * Four hexadecimal characters already provide up to 65,536 possible
	 * directory names at one level.
	 */
	private static final int MAX_SEGMENT_LENGTH = 4;

	/**
	 * Standard first segment length.
	 */
	private static final int STANDARD_FIRST_SEGMENT_LENGTH = 2;

	/**
	 * Standard second segment length.
	 */
	private static final int STANDARD_SECOND_SEGMENT_LENGTH = 1;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates an immutable SHA-256 file path layout.
	 *
	 * <p>
	 * The supplied list is validated and defensively copied to prevent its
	 * modification after the layout has been created.
	 *
	 * @throws NullPointerException     if {@code segmentLengths} or one of its
	 *                                  values is {@code null}
	 * @throws IllegalArgumentException if the list is empty, a segment length is
	 *                                  outside the allowed range, or the combined
	 *                                  length exceeds the SHA-256 hash length
	 */
	public Sha256FilePathLayout {
		segmentLengths = validateAndCopy(segmentLengths);
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Returns the standard SHA-256 file path layout.
	 *
	 * <p>
	 * The standard layout uses segment lengths {@code [2, 1]}.
	 * For a SHA-256 value beginning with {@code ab4}, physical files
	 * are stored under the {@code ab/4/} directory.
	 *
	 * @return the standard SHA-256 file path layout
	 */
	public static Sha256FilePathLayout standard() {
		return at(STANDARD_FIRST_SEGMENT_LENGTH, STANDARD_SECOND_SEGMENT_LENGTH);
	}

	/**
	 * Creates a SHA-256 file path layout from the supplied segment lengths.
	 *
	 * <p>
	 * Example:
	 *
	 * <pre>{@code
	 * Sha256FilePathLayout layout = Sha256FilePathLayout.at(2, 2);
	 * }</pre>
	 *
	 * @param segmentLengths the number of SHA-256 characters used at each
	 *                       directory level
	 * @return the created SHA-256 file path layout
	 * @throws NullPointerException     if {@code segmentLengths} is {@code null}
	 * @throws IllegalArgumentException if the supplied segment configuration is
	 *                                  invalid
	 */
	public static Sha256FilePathLayout at(int... segmentLengths) {
		Objects.requireNonNull(
				segmentLengths,
				"segmentLengths must not be null");

		List<Integer> values = Arrays.stream(segmentLengths)
				.boxed()
				.toList();

		return new Sha256FilePathLayout(values);
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Returns the type of this layout.
	 *
	 * @return {@link FilePathLayoutType#SHA256}
	 */
	@Override
	public FilePathLayoutType getType() {
		return FilePathLayoutType.SHA256;
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Validates the supplied segment lengths and creates an immutable copy.
	 *
	 * @param segmentLengths segment lengths to validate
	 * @return immutable copy of the validated segment lengths
	 * @throws NullPointerException     if the list or one of its values is
	 *                                  {@code null}
	 * @throws IllegalArgumentException if the segment configuration is invalid
	 */
	private static List<Integer> validateAndCopy(List<Integer> segmentLengths) {
		Objects.requireNonNull(segmentLengths, "segmentLengths must not be null");

		if (segmentLengths.isEmpty()) {
			throw new IllegalArgumentException("segmentLengths must not be empty");
		}

		int totalLength = 0;

		for (int index = 0; index < segmentLengths.size(); index++) {
			Integer segmentLength = Objects.requireNonNull(
					segmentLengths.get(index),
					"segmentLength at index " + index + " must not be null");

			if (segmentLength < MIN_SEGMENT_LENGTH
					|| segmentLength > MAX_SEGMENT_LENGTH) {

				throw new IllegalArgumentException(
						"segmentLength at index "
								+ index
								+ " must be between "
								+ MIN_SEGMENT_LENGTH
								+ " and "
								+ MAX_SEGMENT_LENGTH);
			}

			totalLength += segmentLength;
		}

		if (totalLength > SHA256_HEX_LENGTH) {
			throw new IllegalArgumentException("total segment length must not exceed " + SHA256_HEX_LENGTH);
		}

		return List.copyOf(segmentLengths);
	}
}
