/*
 * Copyright (C) 2020 Graylog, Inc.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Server Side Public License, version 1,
 * as published by MongoDB, Inc.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Server Side Public License for more details.
 *
 * You should have received a copy of the Server Side Public License
 * along with this program. If not, see
 * <http://www.mongodb.com/licensing/server-side-public-license>.
 */
import moment from 'moment-timezone';

import { MISSING_BUCKET_NAME, TIMESTAMP_FIELD } from 'views/Constants';
import { FieldTypes } from 'views/logic/fieldtypes/FieldType';

import { concatQueryStrings, edgeClause, escape, formatValueForQuery, predicate } from './QueryHelper';

describe('QueryHelper', () => {
  it('quotes $ in values', () => {
    expect(escape('foo$bar$')).toEqual('foo\\$bar\\$');
  });

  describe('edgeClause', () => {
    it('builds a symmetric compound clause over both fields, bracketed as one group', () => {
      expect(edgeClause({ field: 'source', value: 'a1' }, { field: 'target', value: 'b1' })).toBe(
        '((source:a1 AND target:b1) OR (source:b1 AND target:a1))',
      );
    });

    it('escapes values', () => {
      expect(edgeClause({ field: 'source', value: 'a b' }, { field: 'target', value: 'c:d' })).toBe(
        '((source:"a b" AND target:c\\:d) OR (source:c\\:d AND target:"a b"))',
      );
    });
  });

  describe('concatQueryStrings', () => {
    it('concat queries by default with AND and brackets', () => {
      const result = concatQueryStrings(['field1:value1 OR field2:value2', 'field3:value3']);

      expect(result).toEqual('(field1:value1 OR field2:value2) AND (field3:value3)');
    });

    it('concat queries with custom operator and without brackets', () => {
      const result = concatQueryStrings(['field1:value1 OR field2:value2', 'field3:value3'], {
        operator: 'OR',
        withBrackets: false,
      });

      expect(result).toEqual('field1:value1 OR field2:value2 OR field3:value3');
    });

    it('filtrate empty query strings', () => {
      const result = concatQueryStrings(['     ', 'field1:value1 OR field2:value2', ' ', 'field3:value3', '']);

      expect(result).toEqual('(field1:value1 OR field2:value2) AND (field3:value3)');
    });

    it('doesnt wrap in brackets if we have only one query string', () => {
      const result = concatQueryStrings(['     ', 'field1:value1 OR field2:value2', ' ', '']);

      expect(result).toEqual('field1:value1 OR field2:value2');
    });

    it('handles null query strings', () => {
      const result = concatQueryStrings([undefined, 'field1:value1 OR field2:value2', null, '']);

      expect(result).toEqual('field1:value1 OR field2:value2');
    });
  });

  describe('formatValueForQuery', () => {
    it('escapes string values', () => {
      expect(formatValueForQuery('foo:bar', FieldTypes.STRING(), 'foo')).toEqual('foo\\:bar');
    });

    it('quotes string values containing whitespace', () => {
      expect(formatValueForQuery('foo bar', FieldTypes.STRING(), 'foo')).toEqual('"foo bar"');
    });

    it('formats dynamic date values as quoted ISO 8601 UTC timestamps', () => {
      expect(formatValueForQuery('2026-10-08T09:05:06.000+02:00', FieldTypes.DATE(), 'custom_date')).toEqual(
        '"2026-10-08T07:05:06.000Z"',
      );
    });

    it.each([
      TIMESTAMP_FIELD,
      'gl2_receive_timestamp',
      'gl2_original_timestamp',
      'gl2_processing_timestamp',
      'timestamp_processing',
      'timerange_start',
      'timerange_end',
    ])('formats Graylog-managed date field %s in the Graylog indexer format', (field) => {
      expect(formatValueForQuery('2026-10-08T09:05:06.000+02:00', FieldTypes.DATE(), field)).toEqual(
        '"2026-10-08 07:05:06.000"',
      );
    });

    describe('in a non-UTC browser time zone', () => {
      beforeEach(() => {
        moment.tz.setDefault('Europe/Berlin');
      });

      afterEach(() => {
        moment.tz.setDefault();
      });

      it.each([
        [TIMESTAMP_FIELD, '"2026-10-08 07:05:06.000"'],
        ['custom_date', '"2026-10-08T07:05:06.000Z"'],
      ])('treats date values without offset of field %s as UTC', (field, expected) => {
        expect(formatValueForQuery('2026-10-08 07:05:06.000', FieldTypes.DATE(), field)).toEqual(expected);
      });

      it('keeps the offset of date values with offset', () => {
        expect(formatValueForQuery('2026-10-08T09:05:06.000+02:00', FieldTypes.DATE(), TIMESTAMP_FIELD)).toEqual(
          '"2026-10-08 07:05:06.000"',
        );
      });
    });
  });

  describe('predicate', () => {
    it('creates simple field/value predicate for strings', () => {
      expect(predicate('foo', 'bar')).toEqual('foo:bar');
    });

    it('creates simple field/value predicate for numbers', () => {
      expect(predicate('foo', 23)).toEqual('foo:23');
    });

    it('treats missing value bucket correctly', () => {
      expect(predicate('foo', MISSING_BUCKET_NAME)).toEqual('NOT _exists_:foo');
      expect(predicate('foo', escape(MISSING_BUCKET_NAME))).toEqual('NOT _exists_:foo');
    });
  });
});
