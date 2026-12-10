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
package org.graylog.integrations.inputs.paloalto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test parsing of raw PAN message templates.
 */
public class PaloAltoTemplateTest {

    public static final String DEFAULT_HEADER = "field,position,type";

    @Test
    public void parseTest() throws Exception {

        PaloAltoTemplates builder = PaloAltoTemplates.newInstance(PaloAltoTemplateDefaults.SYSTEM_TEMPLATE,
                                                                  PaloAltoTemplateDefaults.THREAT_TEMPLATE,
                                                                  PaloAltoTemplateDefaults.TRAFFIC_TEMPLATE);

        // Verify that the correct number of fields were parsed.
        assertEquals(22, builder.getSystemMessageTemplate().getFields().size());
        assertEquals(74, builder.getThreatMessageTemplate().getFields().size());
        assertEquals(64, builder.getTrafficMessageTemplate().getFields().size());
    }

    @Test
    public void verifyCSVValidation() {

        // Verify header checking.
        PaloAltoTemplates templates = PaloAltoTemplates.newInstance("badheader",
                                                                    DEFAULT_HEADER,
                                                                    DEFAULT_HEADER);
        assertEquals(3, templates.getAllErrors().size());
        templates.getAllErrors().forEach(error ->
            assertTrue(error.contains("The header row is invalid")));

        // Verify that invalid value messages returned for invalid values.
        templates = PaloAltoTemplates.newInstance("field,position,type\n" +
                                                  "badvalue",
                                                  DEFAULT_HEADER,
                                                  DEFAULT_HEADER);

        templates.getAllErrors().forEach(error ->
            assertTrue(error.contains("[] is not a valid")));
    }

    @Test
    public void verifyPositionValidation() {
        final PaloAltoTemplates templates = PaloAltoTemplates.newInstance(DEFAULT_HEADER + "\n" +
                                                                          "valid,1,STRING\n" +
                                                                          "negative,-1,STRING\n" +
                                                                          "signed,+1,STRING\n" +
                                                                          "supplementary,\uD835\uDFD9,STRING\n" +
                                                                          "overflow,99999999999,STRING",
                                                                          DEFAULT_HEADER,
                                                                          DEFAULT_HEADER);

        assertEquals(1, templates.getSystemMessageTemplate().getFields().size());
        assertEquals(1, templates.getSystemMessageTemplate().getFields().first().position());
        final List<String> errors = templates.getSystemMessageTemplate().getParseErrors();
        assertEquals(4, errors.size());
        assertTrue(errors.get(0).contains("[-1] is not a valid positive integer value"));
        assertTrue(errors.get(1).contains("[+1] is not a valid positive integer value"));
        assertTrue(errors.get(2).contains("[\uD835\uDFD9] is not a valid positive integer value"));
        assertTrue(errors.get(3).contains("[99999999999] is not a valid positive integer value"));
    }
}