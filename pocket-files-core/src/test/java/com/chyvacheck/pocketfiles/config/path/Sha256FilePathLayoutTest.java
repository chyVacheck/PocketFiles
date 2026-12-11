/**
 * @file Sha256FilePathLayoutTest.java
 * @module pocket-files-core
 * @description Verifies the behavior of Sha256FilePathLayout.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.config.path;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Sha256FilePathLayoutTest {

	// ? constructor

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCreateLayoutUsingList() {
		// Act
		Sha256FilePathLayout layout = new Sha256FilePathLayout(List.of(2, 2, 1));

		// Assert
		assertEquals(List.of(2, 2, 1), layout.segmentLengths());
	}

	// ? at

	@Test
	void shouldCreateLayoutUsingStaticFactory() {
		// Act
		Sha256FilePathLayout layout = Sha256FilePathLayout.at(2, 2);

		// Assert
		assertEquals(List.of(2, 2), layout.segmentLengths());
	}

	@Test
	void shouldCreateStandardLayout() {
		// Act
		Sha256FilePathLayout layout = Sha256FilePathLayout.standard();

		// Assert
		assertEquals(List.of(2, 1), layout.segmentLengths());
	}

	@Test
	void shouldReturnSha256LayoutType() {
		// Arrange
		FilePathLayout layout = Sha256FilePathLayout.at(2, 1);

		// Act
		FilePathLayoutType type = layout.getType();

		// Assert
		assertEquals(FilePathLayoutType.SHA256, type);
	}

	@Test
	void shouldDefensivelyCopySegmentLengths() {
		// Arrange
		List<Integer> segmentLengths = new ArrayList<>(List.of(2, 2));

		// Act
		Sha256FilePathLayout layout = new Sha256FilePathLayout(segmentLengths);

		segmentLengths.add(1);

		// Assert
		assertEquals(List.of(2, 2), layout.segmentLengths());
	}

	@Test
	void shouldExposeImmutableSegmentLengths() {
		// Arrange
		Sha256FilePathLayout layout = Sha256FilePathLayout.at(2, 2);

		// Act + Assert
		assertThrows(
				UnsupportedOperationException.class,
				() -> layout.segmentLengths().add(1));
	}

	@Test
	void shouldAllowMinimumSegmentLength() {
		// Act
		Sha256FilePathLayout layout = Sha256FilePathLayout.at(1);

		// Assert
		assertEquals(List.of(1), layout.segmentLengths());
	}

	@Test
	void shouldAllowMaximumSegmentLength() {
		// Act
		Sha256FilePathLayout layout = Sha256FilePathLayout.at(4);

		// Assert
		assertEquals(List.of(4), layout.segmentLengths());
	}

	@Test
	void shouldAllowTotalSegmentLengthEqualToSha256Length() {
		// Arrange
		List<Integer> segmentLengths = Collections.nCopies(16, 4);

		// Act
		Sha256FilePathLayout layout = new Sha256FilePathLayout(segmentLengths);

		// Assert
		assertEquals(segmentLengths, layout.segmentLengths());
	}

	@Test
	void shouldThrowExceptionWhenSegmentArrayIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> Sha256FilePathLayout.at((int[]) null));

		assertEquals("segmentLengths must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentListIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new Sha256FilePathLayout(null));

		assertEquals("segmentLengths must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentLengthsAreEmpty() {
		// Act + Assert
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				Sha256FilePathLayout::at);

		assertEquals("segmentLengths must not be empty", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentLengthIsNull() {
		// Arrange
		List<Integer> segmentLengths = Arrays.asList(2, null, 1);

		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new Sha256FilePathLayout(segmentLengths));

		assertEquals("segmentLength at index 1 must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentLengthIsZero() {
		// Act + Assert
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> Sha256FilePathLayout.at(2, 0));

		assertEquals("segmentLength at index 1 must be between 1 and 4", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentLengthIsNegative() {
		// Act + Assert
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> Sha256FilePathLayout.at(-1, 2));

		assertEquals("segmentLength at index 0 must be between 1 and 4", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenSegmentLengthExceedsMaximum() {
		// Act + Assert
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> Sha256FilePathLayout.at(2, 5));

		assertEquals("segmentLength at index 1 must be between 1 and 4", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenTotalSegmentLengthExceedsSha256Length() {
		// Arrange
		List<Integer> segmentLengths = Collections.nCopies(17, 4);

		// Act + Assert
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> new Sha256FilePathLayout(segmentLengths));

		assertEquals(
				"total segment length must not exceed 64",
				exception.getMessage());
	}

}
