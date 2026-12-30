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
package org.graylog.datanode.filesystem.index;

import org.assertj.core.api.Assertions;
import org.graylog.datanode.filesystem.index.dto.IndexInformation;
import org.graylog.datanode.filesystem.index.dto.IndexerDirectoryInformation;
import org.graylog.datanode.filesystem.index.dto.ShardInformation;
import org.graylog.datanode.filesystem.index.indexreader.Lucene9ShardStatsParser;
import org.graylog.datanode.filesystem.index.indexreader.ShardStatsParserImpl;
import org.graylog.datanode.filesystem.index.statefile.Lucene9StateFileParser;
import org.graylog.datanode.filesystem.index.statefile.StateFileParserImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

class IndicesDirectoryParserTest {


    private IndicesDirectoryParser parser;

    @BeforeEach
    void setUp() {
        parser = new IndicesDirectoryParser(new StateFileParserImpl(), new ShardStatsParserImpl(),
                new Lucene9StateFileParser(), new Lucene9ShardStatsParser());
    }

    @Test
    void testOpensearch2() throws URISyntaxException {
        final URI uri = getClass().getResource("/indices/opensearch2").toURI();
        final IndicesDirectoryParseResult parseResult = parser.parse(Path.of(uri));
        Assertions.assertThat(parseResult.requiredDistribution()).isEqualTo(RequiredOpensearchDistribution.CURRENT);
        final IndexerDirectoryInformation result = parseResult.info();
        Assertions.assertThat(result.nodes())
                .hasSize(1)
                .allSatisfy(node -> {
                    Assertions.assertThat(node.nodeVersion()).isEqualTo("2.10.0");
                    Assertions.assertThat(node.indices())
                            .hasSize(6)
                            .extracting(IndexInformation::indexName)
                            .contains(".opensearch-sap-log-types-config", ".plugins-ml-config", "graylog_0", ".opensearch-observability", ".opendistro_security", "security-auditlog-2023.11.24");

                    final IndexInformation graylog_0 = node.indices().stream().filter(i -> i.indexName().equals("graylog_0")).findFirst().orElseThrow(() -> new RuntimeException("Failed to detect graylog_0 index"));

                    Assertions.assertThat(graylog_0.indexVersionCreated()).isEqualTo("2.10.0");

                    Assertions.assertThat(graylog_0.shards())
                            .hasSize(1)
                            .allSatisfy(shard -> {
                                Assertions.assertThat(shard.documentsCount()).isEqualTo(1);
                                Assertions.assertThat(shard.name()).isEqualTo("S0");
                                Assertions.assertThat(shard.primary()).isEqualTo(true);
                                Assertions.assertThat(shard.minLuceneVersion()).isEqualTo("9.7.0");
                            });
                });
    }

    @Test
    void testOpensearch1() throws URISyntaxException {
        // Lucene 8 segments, only readable through the Lucene 9 compatibility parsers
        final URI uri = getClass().getResource("/indices/opensearch1").toURI();
        final IndicesDirectoryParseResult parseResult = parser.parse(Path.of(uri));
        Assertions.assertThat(parseResult.requiredDistribution()).isEqualTo(RequiredOpensearchDistribution.COMPAT);
        Assertions.assertThat(parseResult.info().nodes())
                .singleElement()
                .satisfies(node -> {
                    Assertions.assertThat(node.nodeVersion()).isEqualTo("1.3.0");
                    Assertions.assertThat(node.indices())
                            .singleElement()
                            .satisfies(index -> Assertions.assertThat(index.shards())
                                    .singleElement()
                                    .satisfies(shard -> {
                                        Assertions.assertThat(shard.documentsCount()).isEqualTo(1);
                                        Assertions.assertThat(shard.minLuceneVersion()).isEqualTo("8.10.1");
                                    }));
                });
    }


    @Test
    void testElasticsearch7() throws URISyntaxException {
        // Elasticsearch 7 also wrote Lucene 8 segments
        final URI uri = getClass().getResource("/indices/elasticsearch7").toURI();
        final IndicesDirectoryParseResult parseResult = parser.parse(Path.of(uri));
        Assertions.assertThat(parseResult.requiredDistribution()).isEqualTo(RequiredOpensearchDistribution.COMPAT);
        Assertions.assertThat(parseResult.info().nodes())
                .singleElement()
                .satisfies(node -> {
                    Assertions.assertThat(node.nodeVersion()).isEqualTo("7.10.0");
                    Assertions.assertThat(node.indices())
                            .flatExtracting(IndexInformation::shards)
                            .extracting(ShardInformation::minLuceneVersion)
                            .containsOnly("8.7.0");
                });
    }

    @Test
    void testElasticsearch6() throws URISyntaxException {
        // Lucene 7 segments, out of reach for both the current and the compatibility parser
        final URI uri = getClass().getResource("/indices/elasticsearch6").toURI();
        Assertions.assertThatThrownBy(() -> parser.parse(Path.of(uri)))
                .isInstanceOf(IncompatibleIndexVersionException.class);

    }

    @Test
    void testEmptyDataDir(@TempDir Path tempDir) {
        final IndicesDirectoryParseResult parseResult = parser.parse(tempDir);
        Assertions.assertThat(parseResult.info()).isNotNull();
        Assertions.assertThat(parseResult.info().nodes()).isEmpty();
        Assertions.assertThat(parseResult.requiredDistribution()).isEqualTo(RequiredOpensearchDistribution.CURRENT);
    }

    @Test
    void testNonExistentPath() {
        Assertions.assertThatThrownBy(() -> parser.parse(Path.of("/nonexistent/does/not/exist")))
                .isInstanceOf(IndexerInformationParserException.class);
    }

    @Test
    void testPathIsNotDirectory(@TempDir Path tempDir) throws IOException {
        final Path file = Files.createFile(tempDir.resolve("file.dat"));
        Assertions.assertThatThrownBy(() -> parser.parse(file))
                .isInstanceOf(IndexerInformationParserException.class);
    }

    @Test
    void testNodesDirectoryExistsButEmpty(@TempDir Path tempDir) throws IOException {
        Files.createDirectory(tempDir.resolve("nodes"));
        final IndicesDirectoryParseResult parseResult = parser.parse(tempDir);
        Assertions.assertThat(parseResult.info().nodes()).isEmpty();
    }

    @Test
    void testNodeWithoutIndicesDirectoryIsReportedFromItsStateFile(@TempDir Path tempDir) throws Exception {
        // Layout of a dedicated cluster manager: node state, but no indices directory at all
        final Path stateDir = Files.createDirectories(tempDir.resolve("nodes/0/_state"));
        final Path fixtureState = Path.of(getClass().getResource("/indices/opensearch2/nodes/0/_state/node-1.st").toURI());
        Files.copy(fixtureState, stateDir.resolve("node-1.st"));

        final IndicesDirectoryParseResult parseResult = parser.parse(tempDir);
        Assertions.assertThat(parseResult.info().nodes())
                .singleElement()
                .satisfies(node -> {
                    Assertions.assertThat(node.nodeVersion()).isEqualTo("2.10.0");
                    Assertions.assertThat(node.indices()).isEmpty();
                    Assertions.assertThat(node.isEmpty()).isTrue();
                    Assertions.assertThat(node.isInitialized()).isTrue();
                });
    }

    @Test
    void testUncommittedShardIsSkipped(@TempDir Path tempDir) throws Exception {
        final Path fixture = Path.of(getClass().getResource("/indices/opensearch2").toURI());
        copyDirectory(fixture, tempDir);
        // A shard created but never committed: the index directory holds only a write.lock, no segments_N file
        final Path uncommittedShard = Files.createDirectories(tempDir.resolve("nodes/0/indices/7z16oEKPTjivI0qd4tv36Q/1/index"));
        Files.createFile(uncommittedShard.resolve("write.lock"));

        final IndexInformation graylog = parser.parse(tempDir).info().nodes().getFirst().indices().stream()
                .filter(i -> "graylog_0".equals(i.indexName()))
                .findFirst()
                .orElseThrow();
        Assertions.assertThat(graylog.shards())
                .singleElement()
                .satisfies(shard -> {
                    Assertions.assertThat(shard.name()).isEqualTo("S0");
                    Assertions.assertThat(shard.documentsCount()).isEqualTo(1);
                });
    }

    @Test
    void testIndexWithoutStateDirectoryFallsBackToIndexId(@TempDir Path tempDir) throws Exception {
        final Path fixture = Path.of(getClass().getResource("/indices/opensearch2").toURI());
        copyDirectory(fixture, tempDir);
        final Path indexDir = tempDir.resolve("nodes/0/indices/7z16oEKPTjivI0qd4tv36Q");
        final Path stateDir = indexDir.resolve(IndicesDirectoryParser.STATE_DIR_NAME);
        try (Stream<Path> files = Files.list(stateDir)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
        Files.delete(stateDir);

        final List<IndexInformation> indices = parser.parse(tempDir).info().nodes().getFirst().indices();
        Assertions.assertThat(indices).hasSize(6);
        Assertions.assertThat(indices)
                .filteredOn(i -> "7z16oEKPTjivI0qd4tv36Q".equals(i.indexName()))
                .singleElement()
                .satisfies(index -> Assertions.assertThat(index.shards()).hasSize(1));
    }

    private static void copyDirectory(Path source, Path target) throws IOException {
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                final Path destination = target.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.copy(path, destination);
                }
            }
        }
    }

    @Test
    void testNodeDirectoryWithoutStateIsIgnored(@TempDir Path tempDir) throws IOException {
        Files.createDirectories(tempDir.resolve("nodes/0"));
        Assertions.assertThat(parser.parse(tempDir).info().nodes()).isEmpty();
    }

    @Test
    void testOpensearch2IndicesAreSortedAlphabetically() throws URISyntaxException {
        final URI uri = getClass().getResource("/indices/opensearch2").toURI();
        final List<String> indexNames = parser.parse(Path.of(uri)).info().nodes().getFirst().indices().stream()
                .map(IndexInformation::indexName)
                .toList();
        Assertions.assertThat(indexNames).isSorted();
    }

    @Test
    void testOpensearch2AllIndicesHaveOneShard() throws URISyntaxException {
        final URI uri = getClass().getResource("/indices/opensearch2").toURI();
        Assertions.assertThat(parser.parse(Path.of(uri)).info().nodes().getFirst().indices())
                .hasSize(6)
                .allSatisfy(index -> Assertions.assertThat(index.shards()).hasSize(1));
    }

    @Test
    void testOpensearch2SecurityAuditlogHasMultipleDocuments() throws URISyntaxException {
        final URI uri = getClass().getResource("/indices/opensearch2").toURI();
        final IndexInformation auditlog = parser.parse(Path.of(uri)).info().nodes().getFirst().indices().stream()
                .filter(i -> "security-auditlog-2023.11.24".equals(i.indexName()))
                .findFirst()
                .orElseThrow();
        // lmXxSRU5RkGiY4rPrDBAjQ has four separate segments (_5/_6/_7/_8), each with documents
        Assertions.assertThat(auditlog.shards().getFirst().documentsCount()).isGreaterThan(1);
    }

    @Test
    void testOpensearch2GraylogIndexHasCreationDate() throws URISyntaxException {
        final URI uri = getClass().getResource("/indices/opensearch2").toURI();
        final IndexInformation graylog = parser.parse(Path.of(uri)).info().nodes().getFirst().indices().stream()
                .filter(i -> "graylog_0".equals(i.indexName()))
                .findFirst()
                .orElseThrow();
        Assertions.assertThat(graylog.creationDate())
                .isNotNull()
                .matches("\\d{4}-\\d{2}-\\d{2}");
    }
}
