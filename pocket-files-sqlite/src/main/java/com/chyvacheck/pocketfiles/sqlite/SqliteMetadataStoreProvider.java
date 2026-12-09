package com.chyvacheck.pocketfiles.sqlite;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.MetadataStoreProvider;

/** Makes SQLite available to the default PocketFiles factory. */
public final class SqliteMetadataStoreProvider implements MetadataStoreProvider {

	@Override
	public MetadataStore createStore(PocketFilesConfig config) {
		return new SqliteMetadataStore(config);
	}
}
