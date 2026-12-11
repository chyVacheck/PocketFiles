/**
 * @file JdbcValueUtils.java
 * @module pocket-files-sqlite
 * @description Maps nullable metadata values between Java and JDBC.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.metadata.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Objects;

/**
 * Provides utility operations for reading and writing nullable JDBC values.
 *
 * <p>
 * This class centralizes the handling of boxed values that may correspond to
 * SQL {@code NULL}.
 */
final class JdbcValueUtils {

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Prevents creation of utility class instances.
	 */
	private JdbcValueUtils() {
		// Utility class should not be instantiated.
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Sets a nullable {@link Long} value on a prepared statement.
	 *
	 * <p>
	 * When the supplied value is {@code null}, an SQL {@code NULL} value is
	 * written instead.
	 *
	 * @param statement the prepared statement to update
	 * @param index     the one-based JDBC parameter index
	 * @param value     the value to write, or {@code null}
	 * @throws NullPointerException if {@code statement} is {@code null}
	 * @throws SQLException         if the parameter cannot be written
	 */
	static void setLongOrNull(
			PreparedStatement statement,
			int index,
			Long value) throws SQLException {

		Objects.requireNonNull(
				statement,
				"statement must not be null");

		if (value == null) {
			statement.setNull(index, Types.INTEGER);
			return;
		}

		statement.setLong(index, value);
	}

	/**
	 * Reads a nullable {@link Long} value from the current result set row.
	 *
	 * <p>
	 * The method uses {@link ResultSet#wasNull()} to distinguish an SQL
	 * {@code NULL} value from the numeric value {@code 0}.
	 *
	 * @param resultSet  the result set positioned on a valid row
	 * @param columnName the name of the column to read
	 * @return the stored value, or {@code null} when the SQL value is
	 *         {@code NULL}
	 * @throws NullPointerException if {@code resultSet} or
	 *                              {@code columnName} is {@code null}
	 * @throws SQLException         if the column cannot be read
	 */
	static Long getLongOrNull(
			ResultSet resultSet,
			String columnName) throws SQLException {

		Objects.requireNonNull(
				resultSet,
				"resultSet must not be null");
		Objects.requireNonNull(
				columnName,
				"columnName must not be null");

		long value = resultSet.getLong(columnName);

		if (resultSet.wasNull()) {
			return null;
		}

		return value;
	}
}
