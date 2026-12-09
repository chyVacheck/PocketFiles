package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

/** Discovers the default store when the caller does not supply one explicitly. */
public interface MetadataStoreProvider {

	/** Creates an uninitialized store for the given PocketFiles configuration. */
	MetadataStore createStore(PocketFilesConfig config);
}
