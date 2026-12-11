/**
 * @file PocketFilesConfigTest.java
 * @module pocket-files-core
 * @description Verifies the behavior of PocketFilesConfig.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.config;

import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.config.path.FilePathLayout;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PocketFilesConfigTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final Path BASE_DIRECTORY = Path.of("/tmp/pocket-files");

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCreateConfigWithBaseDirectory() {
		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.build();

		// Assert
		assertEquals(BASE_DIRECTORY, config.getBaseDirectory());
	}

	@Test
	void shouldUseSha256LayoutByDefault() {
		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.build();

		// Assert
		assertEquals(Sha256FilePathLayout.standard(), config.getFilePathLayout());
	}

	@Test
	void shouldCreateConfigWithCustomDateLayout() {
		// Arrange
		FilePathLayout layout = DateFilePathLayout.at(DirectoryDepth.HOUR);

		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.filePathLayout(layout)
				.build();

		// Assert
		assertEquals(
				layout,
				config.getFilePathLayout());
	}

	@Test
	void shouldCreateConfigWithSha256Layout() {
		// Arrange
		FilePathLayout layout = Sha256FilePathLayout.at(2, 2);

		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.filePathLayout(layout)
				.build();

		// Assert
		assertEquals(
				layout,
				config.getFilePathLayout());
	}

	@Test
	void shouldUseStandardSha256FilePathLayoutByDefault() {
		// Arrange
		FilePathLayout layout = Sha256FilePathLayout.standard();

		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.build();

		// Assert
		assertEquals(layout, config.getFilePathLayout());
	}

	@Test
	@SuppressWarnings("deprecation")
	void shouldSupportLegacyDirectoryDepthConfiguration() {
		// Act
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.directoryDepth(DirectoryDepth.MONTH)
				.build();

		// Assert
		assertEquals(
				DateFilePathLayout.at(DirectoryDepth.MONTH),
				config.getFilePathLayout());

		assertEquals(
				DirectoryDepth.MONTH,
				config.getDirectoryDepth());
	}

	@Test
	@SuppressWarnings("deprecation")
	void shouldThrowExceptionWhenDirectoryDepthIsRequestedForSha256Layout() {
		// Arrange
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(BASE_DIRECTORY)
				.filePathLayout(Sha256FilePathLayout.at(2, 2))
				.build();

		// Act + Assert
		IllegalStateException exception = assertThrows(
				IllegalStateException.class,
				config::getDirectoryDepth);

		assertEquals("directoryDepth is available only for DATE file path layout", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenBaseDirectoryIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> PocketFilesConfig.builder().build());

		assertEquals("baseDirectory must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenFilePathLayoutIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> PocketFilesConfig.builder()
						.baseDirectory(BASE_DIRECTORY)
						.filePathLayout(null)
						.build());

		assertEquals("filePathLayout must not be null", exception.getMessage());
	}

	@Test
	@SuppressWarnings("deprecation")
	void shouldThrowExceptionWhenLegacyDirectoryDepthIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> PocketFilesConfig.builder()
						.baseDirectory(BASE_DIRECTORY)
						.directoryDepth(null));

		assertEquals("directoryDepth must not be null", exception.getMessage());
	}
}
