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
package org.graylog.plugins.threatintel.functions.bitdefender;

/**
 * Names of the lookup tables used by the Bitdefender pipeline functions. They are created by the Bitdefender
 * Threat Intelligence content pack.
 */
public final class BitdefenderLookupTables {
    public static final String IP = "bitdefender-intel-ip";
    public static final String DOMAIN = "bitdefender-intel-domain";
    public static final String URL = "bitdefender-intel-url";
    public static final String FILE = "bitdefender-intel-file";
    public static final String CVE = "bitdefender-intel-cve";
    public static final String IP_BLOCKLIST = "bitdefender-ip-blocklist";

    private BitdefenderLookupTables() {
    }
}
