/**
 * @file PocketFilesMetadataStoreTest.java
 * @module pocket-files-core
 * @description Verifies PocketFiles wiring with an explicitly supplied metadata store.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Proxy;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies diagnostic messages with no implementation modules on the classpath.
 */
class PocketFilesMetadataStoreTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path directory;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void namesRequiredContentAdapterWhenNoProviderIsInstalled() {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var store = (MetadataStore) Proxy.newProxyInstance(
				MetadataStore.class.getClassLoader(),
				new Class<?>[]{MetadataStore.class},
				(proxy, method, args) -> {
					throw new AssertionError("Metadata adapter must not be used: " + method.getName());
				});
		var failure = assertThrows(IllegalStateException.class, () -> PocketFiles.createWithStore(config, store));
		assertTrue(failure.getMessage().contains("pocket-files-filesystem"));
	}

	@Test
	void namesRequiredAdapterIfThereIsNoDefaultMetadataProvider() {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var failure = assertThrows(IllegalStateException.class, () -> PocketFiles.create(config));
		assertTrue(failure.getMessage().contains("No metadata backend found"));
	}
}
