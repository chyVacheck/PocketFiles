/**
 * @file FilePathStrategyFactoryTest.java
 * @module pocket-files-filesystem
 * @description Verifies the behavior of FilePathStrategyFactory.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FilePathStrategyFactoryTest {

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldCreateDateFilePathStrategy() {
		// Act
		FilePathStrategy strategy = FilePathStrategyFactory.at(
				DateFilePathLayout.at(DirectoryDepth.DAY));

		// Assert
		assertInstanceOf(DateFilePathStrategy.class, strategy);
	}

	@Test
	void shouldCreateSha256FilePathStrategy() {
		// Act
		FilePathStrategy strategy = FilePathStrategyFactory.at(
				Sha256FilePathLayout.at(2, 2));

		// Assert
		assertInstanceOf(Sha256FilePathStrategy.class, strategy);
	}

	@Test
	void shouldThrowExceptionWhenLayoutIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> FilePathStrategyFactory.at(null));

		assertEquals("layout must not be null", exception.getMessage());
	}
}
