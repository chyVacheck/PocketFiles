/**
 * @file PhysicalFileStatusTest.java
 * @module pocket-files-core
 * @description Verifies the behavior of PhysicalFileStatus.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.status;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PhysicalFileStatusTest {

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldReturnCode() {
		assertEquals(0, PhysicalFileStatus.PENDING.getCode());
		assertEquals(1, PhysicalFileStatus.ACTIVE.getCode());
		assertEquals(2, PhysicalFileStatus.ORPHANED.getCode());
		assertEquals(3, PhysicalFileStatus.DELETED.getCode());
		assertEquals(4, PhysicalFileStatus.MISSING.getCode());
		assertEquals(5, PhysicalFileStatus.FAILED.getCode());
		assertEquals(6, PhysicalFileStatus.PURGING.getCode());
	}

	@Test
	void shouldReturnStatusFromCode() {
		assertEquals(PhysicalFileStatus.PENDING, PhysicalFileStatus.fromCode(0));
		assertEquals(PhysicalFileStatus.ACTIVE, PhysicalFileStatus.fromCode(1));
		assertEquals(PhysicalFileStatus.ORPHANED, PhysicalFileStatus.fromCode(2));
		assertEquals(PhysicalFileStatus.DELETED, PhysicalFileStatus.fromCode(3));
		assertEquals(PhysicalFileStatus.MISSING, PhysicalFileStatus.fromCode(4));
		assertEquals(PhysicalFileStatus.FAILED, PhysicalFileStatus.fromCode(5));
		assertEquals(PhysicalFileStatus.PURGING, PhysicalFileStatus.fromCode(6));
	}

	@Test
	void shouldThrowExceptionWhenCodeIsUnknown() {
		IllegalArgumentException exception = assertThrows(
				IllegalArgumentException.class,
				() -> PhysicalFileStatus.fromCode(7));

		assertEquals("Unknown physical file status code: 7", exception.getMessage());
	}
}
