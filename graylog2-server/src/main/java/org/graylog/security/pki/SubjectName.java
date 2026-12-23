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
package org.graylog.security.pki;

import org.bouncycastle.asn1.ASN1Encodable;
import org.bouncycastle.asn1.ASN1PrintableString;
import org.bouncycastle.asn1.ASN1String;
import org.bouncycastle.asn1.ASN1UTF8String;
import org.bouncycastle.asn1.ASN1UniversalString;
import org.bouncycastle.asn1.DERUTF8String;
import org.bouncycastle.asn1.x500.AttributeTypeAndValue;
import org.bouncycastle.asn1.x500.RDN;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.X500NameBuilder;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x500.style.IETFUtils;

import javax.security.auth.x500.X500Principal;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A certificate subject. Values are escaped and encoded by this class, so callers never build a distinguished
 * name by joining strings.
 */
public final class SubjectName {
    private static final Charset UTF_32BE = Charset.forName("UTF-32BE");

    private final byte[] encoded;

    private SubjectName(byte[] encoded) {
        this.encoded = encoded;
    }

    /**
     * A subject with only a common name.
     */
    public static SubjectName cn(String commonName) {
        if (commonName == null || commonName.isBlank()) {
            throw new IllegalArgumentException("Common name must not be blank");
        }
        // The value is encoded as given. Handing the string to the builder instead would let it interpret a leading
        // '#' as raw DER and a backslash as an escape.
        return of(new X500NameBuilder(BCStyle.INSTANCE).addRDN(BCStyle.CN, new DERUTF8String(commonName)).build());
    }

    /**
     * The subject exactly as another certificate or request encodes it.
     */
    public static SubjectName of(X500Principal principal) {
        return new SubjectName(principal.getEncoded());
    }

    static SubjectName of(X500Name name) {
        try {
            return new SubjectName(name.getEncoded());
        } catch (IOException e) {
            throw new PkiException("Cannot encode subject name", e);
        }
    }

    /**
     * @return this subject with an organization appended
     */
    public SubjectName o(String organization) {
        if (organization == null || organization.isBlank()) {
            throw new IllegalArgumentException("Organization must not be blank");
        }
        final X500NameBuilder builder = new X500NameBuilder(BCStyle.INSTANCE);
        for (final RDN rdn : toX500Name().getRDNs()) {
            if (rdn.isMultiValued()) {
                builder.addMultiValuedRDN(rdn.getTypesAndValues());
            } else {
                builder.addRDN(rdn.getFirst());
            }
        }
        return of(builder.addRDN(BCStyle.O, new DERUTF8String(organization)).build());
    }

    /**
     * @return the first common name of this subject, if it has one
     */
    public Optional<String> commonName() {
        return commonNames().stream().findFirst();
    }

    /**
     * @return every common name of this subject in encoded order, including those inside multi-valued attributes
     */
    public List<String> commonNames() {
        final List<String> names = new ArrayList<>();
        for (final RDN rdn : toX500Name().getRDNs()) {
            for (final AttributeTypeAndValue attribute : rdn.getTypesAndValues()) {
                if (BCStyle.CN.equals(attribute.getType())) {
                    // The plain value, not its escaped string form: callers compare it with names.
                    names.add(text(attribute.getValue()));
                }
            }
        }
        return List.copyOf(names);
    }

    private static String text(ASN1Encodable value) {
        return switch (value) {
            // BouncyCastle returns a hex dump for this type, while the JDK decodes it. Checks on a name must see
            // the text that other programs see.
            case ASN1UniversalString universal -> new String(universal.getOctets(), UTF_32BE);
            case ASN1String string -> string.getString();
            default -> IETFUtils.valueToString(value);
        };
    }

    /**
     * @return true if every common name is encoded as UTF8String or PrintableString, the two types current
     * standards allow. Readers disagree on how to decode the older ones.
     */
    boolean hasOnlyPlainCommonNames() {
        for (final RDN rdn : toX500Name().getRDNs()) {
            for (final AttributeTypeAndValue attribute : rdn.getTypesAndValues()) {
                if (BCStyle.CN.equals(attribute.getType())
                        && !(attribute.getValue() instanceof ASN1UTF8String)
                        && !(attribute.getValue() instanceof ASN1PrintableString)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * @return true if one relative distinguished name of this subject holds more than one attribute, as in
     * {@code OU=x+CN=y}. Readers disagree on which attribute of such a name they report.
     */
    boolean hasMultiValuedRdn() {
        return Arrays.stream(toX500Name().getRDNs()).anyMatch(RDN::isMultiValued);
    }

    public X500Principal toPrincipal() {
        return new X500Principal(encoded);
    }

    X500Name toX500Name() {
        return X500Name.getInstance(encoded);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SubjectName other && Arrays.equals(encoded, other.encoded);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(encoded);
    }

    @Override
    public String toString() {
        return toPrincipal().getName();
    }
}
