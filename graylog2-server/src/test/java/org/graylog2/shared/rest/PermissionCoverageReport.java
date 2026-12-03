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
package org.graylog2.shared.rest;

import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.ScanResult;
import org.glassfish.jersey.server.model.Resource;
import org.graylog2.shared.rest.PermissionCoverage.Endpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.graylog2.shared.utilities.StringUtils.f;

/**
 * Finds the REST endpoints of a module and writes their permission declarations to a report file.
 * <p>
 * Other modules use this class through the {@code graylog2-server} test-jar. It reads only class files and Jersey
 * models.
 */
public final class PermissionCoverageReport {
    private static final Logger LOG = LoggerFactory.getLogger(PermissionCoverageReport.class);
    private static final String HEADER = String.join("\t", "http_method", "path", "java_method", "declaration");

    private PermissionCoverageReport() {
    }

    /**
     * Scans the module of {@code anchor}, writes the report and logs how many endpoints are declared. It never
     * throws, so that a report test does not fail. Problems are logged as warnings.
     *
     * @param anchor   a class in the main classes of the module
     * @param report   the file to write
     * @param packages the packages to scan, with their subpackages
     */
    public static void writeForModule(Class<?> anchor, Path report, String... packages) {
        try {
            final List<Endpoint> endpoints = scanEndpoints(anchor, packages);
            write(endpoints, report);
            if (endpoints.isEmpty()) {
                LOG.warn("Permission coverage report is empty: the scan of the main classes found no REST endpoints");
            }
            final long declared = endpoints.stream().filter(Endpoint::isDeclared).count();
            final long conflicts = endpoints.stream().filter(Endpoint::isConflict).count();
            LOG.info("Permission coverage: {} of {} endpoints declared, {} conflicts. Report: {}",
                    declared, endpoints.size(), conflicts, report.toAbsolutePath());
        } catch (Exception e) {
            LOG.warn("Could not write the permission coverage report", e);
        }
    }

    /**
     * Returns the endpoints of every class with {@code @Path} in the classes directory or jar that contains
     * {@code anchor}. Test classes are not scanned when {@code anchor} is a main class.
     *
     * @param anchor   a class in the main classes of the module
     * @param packages the packages to scan, with their subpackages
     */
    public static List<Endpoint> scanEndpoints(Class<?> anchor, String... packages) {
        final Path classes;
        try {
            classes = Path.of(anchor.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(f("Cannot locate the classes of %s", anchor.getName()), e);
        }
        final List<Resource> resources = new ArrayList<>();
        // enableClasspathEntries is required: without it the scan of the given path finds nothing.
        try (final ScanResult scanResult = new ClassGraph()
                .enableClasspathEntries(classes.toString())
                .enableClassInfo()
                .enableAnnotationInfo()
                .acceptPackages(packages)
                .scan()) {
            for (final ClassInfo classInfo : scanResult.getClassesWithAnnotation(jakarta.ws.rs.Path.class)) {
                try {
                    resources.add(Resource.from(Class.forName(classInfo.getName(), false, anchor.getClassLoader())));
                } catch (ClassNotFoundException | RuntimeException e) {
                    throw new IllegalStateException(f("Cannot build the Jersey model of %s", classInfo.getName()), e);
                }
            }
        }
        return PermissionCoverage.endpoints(resources);
    }

    /**
     * Writes a header and one row per endpoint with HTTP method, path, Java method and declarations as
     * tab-separated values.
     */
    public static void write(List<Endpoint> endpoints, Path report) throws IOException {
        final List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        endpoints.forEach(e -> lines.add(String.join("\t", e.httpMethod(), e.path(), e.javaMethod(), e.declarationSummary())));
        if (report.getParent() != null) {
            Files.createDirectories(report.getParent());
        }
        Files.write(report, lines, StandardCharsets.UTF_8);
    }
}
