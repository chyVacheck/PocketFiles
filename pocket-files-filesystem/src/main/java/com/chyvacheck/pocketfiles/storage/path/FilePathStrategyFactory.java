/**
 * @file FilePathStrategyFactory.java
 * @module pocket-files-filesystem
 * @description Selects the path strategy for a configured layout.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage.path;

import java.util.Objects;

import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.config.path.FilePathLayout;
import com.chyvacheck.pocketfiles.config.path.Sha256FilePathLayout;

/**
 * Creates file path strategies from their corresponding layout
 * configurations.
 *
 * <p>
 * The factory separates strategy selection from file storage orchestration.
 * Each supported {@link FilePathLayout} implementation is converted into the
 * matching {@link FilePathStrategy}.
 *
 * <p>
 * Because {@link FilePathLayout} is sealed, the strategy selection is
 * exhaustive. Adding a new layout implementation requires adding its
 * corresponding strategy to this factory.
 */
public final class FilePathStrategyFactory {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents creation of factory instances.
	 */
	private FilePathStrategyFactory() {
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates a file path strategy for the supplied layout configuration.
	 *
	 * @param layout file path layout configuration
	 * @return strategy corresponding to the supplied layout
	 * @throws NullPointerException if {@code layout} is {@code null}
	 */
	public static FilePathStrategy at(FilePathLayout layout) {
		Objects.requireNonNull(
				layout,
				"layout must not be null");

		return switch (layout) {
			case DateFilePathLayout dateLayout ->
				DateFilePathStrategy.at(dateLayout);

			case Sha256FilePathLayout sha256Layout ->
				Sha256FilePathStrategy.at(sha256Layout);
		};
	}
}
