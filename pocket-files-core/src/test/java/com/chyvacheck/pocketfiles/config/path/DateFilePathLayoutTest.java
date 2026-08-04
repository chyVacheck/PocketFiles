package com.chyvacheck.pocketfiles.config.path;

import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DateFilePathLayoutTest {

	@Test
	void shouldCreateLayoutWithDirectoryDepth() {
		// Act
		DateFilePathLayout layout = DateFilePathLayout.at(DirectoryDepth.DAY);

		// Assert
		assertEquals(DirectoryDepth.DAY, layout.directoryDepth());
	}

	@Test
	void shouldReturnDateLayoutType() {
		// Arrange
		FilePathLayout layout = DateFilePathLayout.at(DirectoryDepth.MONTH);

		// Act
		FilePathLayoutType type = layout.getType();

		// Assert
		assertEquals(FilePathLayoutType.DATE, type);
	}

	@Test
	void shouldThrowExceptionWhenDirectoryDepthIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(NullPointerException.class,
				() -> DateFilePathLayout.at(null));

		assertEquals("directoryDepth must not be null", exception.getMessage());
	}
}
