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

import jakarta.annotation.Nullable;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.apache.lucene.index.IndexFileNames;
import org.graylog.datanode.filesystem.index.dto.IndexInformation;
import org.graylog.datanode.filesystem.index.dto.IndexerDirectoryInformation;
import org.graylog.datanode.filesystem.index.dto.NodeInformation;
import org.graylog.datanode.filesystem.index.dto.ShardInformation;
import org.graylog.datanode.filesystem.index.indexreader.Lucene9ShardStatsParser;
import org.graylog.datanode.filesystem.index.indexreader.ShardStats;
import org.graylog.datanode.filesystem.index.indexreader.ShardStatsParser;
import org.graylog.datanode.filesystem.index.statefile.Lucene9StateFileParser;
import org.graylog.datanode.filesystem.index.statefile.StateFile;
import org.graylog.datanode.filesystem.index.statefile.StateFileParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.graylog2.shared.utilities.StringUtils.f;

@Singleton
public class IndicesDirectoryParser {

    private static final Logger LOG = LoggerFactory.getLogger(IndicesDirectoryParser.class);
    private static final Pattern NUMERIC_DIR = Pattern.compile("\\d+");

    public static final String STATE_DIR_NAME = "_state";
    public static final String STATE_FILE_EXTENSION = ".st";

    private final StateFileParser stateFileParser;
    private final ShardStatsParser shardReader;
    private final StateFileParser compatibilityStateFileParser;
    private final ShardStatsParser compatibilityShardReader;
    private final ExecutorService executor;

    @Inject
    public IndicesDirectoryParser(StateFileParser stateFileParser,
                                  ShardStatsParser shardReader,
                                  Lucene9StateFileParser compatibilityStateFileParser,
                                  Lucene9ShardStatsParser compatibilityShardReader) {
        this.stateFileParser = stateFileParser;
        this.shardReader = shardReader;
        this.compatibilityStateFileParser = compatibilityStateFileParser;
        this.compatibilityShardReader = compatibilityShardReader;
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
    }

    @PreDestroy
    public void close() {
        executor.shutdown();
    }

    public IndicesDirectoryParseResult parse(Path path) {
        // The parser is a singleton and reads may run concurrently, so the flag has to be per invocation
        final AtomicBoolean usedCompatibilityReader = new AtomicBoolean(false);
        final IndexerDirectoryInformation info = parseDirectory(path, usedCompatibilityReader);
        return new IndicesDirectoryParseResult(info, usedCompatibilityReader.get()
                ? RequiredOpensearchDistribution.COMPAT
                : RequiredOpensearchDistribution.CURRENT);
    }

    private IndexerDirectoryInformation parseDirectory(Path path, AtomicBoolean usedCompatibilityReader) {
        if (!Files.exists(path)) {
            throw new IndexerInformationParserException("Path " + path + " does not exist.");
        }

        if (!Files.isDirectory(path)) {
            throw new IndexerInformationParserException("Path " + path + " is not a directory");
        }

        if (!Files.isReadable(path)) {
            throw new IndexerInformationParserException("Path " + path + " is not readable");
        }

        final Path nodesPath = path.resolve("nodes");

        if (!Files.exists(nodesPath)) {
            return IndexerDirectoryInformation.empty(path);
        }

        try (final Stream<Path> nodes = Files.list(nodesPath)) {
            final List<NodeInformation> nodeInformation = nodes.filter(Files::isDirectory)
                    .filter(p -> NUMERIC_DIR.matcher(p.getFileName().toString()).matches())
                    .map(nodePath -> parseNode(nodePath, usedCompatibilityReader))
                    .filter(NodeInformation::isInitialized)
                    .toList();
            return new IndexerDirectoryInformation(path, nodeInformation);
        } catch (IOException e) {
            throw new IndexerInformationParserException("Failed to list nodes", e);
        }
    }

    private NodeInformation parseNode(Path nodePath, AtomicBoolean usedCompatibilityReader) {
        final Path indicesDir = nodePath.resolve("indices");
        if (!Files.exists(indicesDir)) {
            // Dedicated cluster managers, and data nodes that never got a shard assigned, have no indices directory.
            // Their node state file still tells which opensearch generation initialized this directory.
            if (!Files.isDirectory(nodePath.resolve(STATE_DIR_NAME))) {
                return NodeInformation.empty(nodePath);
            }
            return new NodeInformation(nodePath, List.of(), getState(nodePath, "node", usedCompatibilityReader));
        }
        try (Stream<Path> indicesDirs = Files.list(indicesDir)) {
            final StateFile state = getState(nodePath, "node", usedCompatibilityReader);
            // Collect paths eagerly: the underlying DirectoryStream is not thread-safe
            final List<CompletableFuture<IndexInformation>> futures = indicesDirs.toList().stream()
                    .map(p -> CompletableFuture.supplyAsync(() -> parseIndex(p, usedCompatibilityReader), executor))
                    .toList();
            final List<IndexInformation> indices = awaitAll(futures).stream()
                    .sorted(Comparator.comparing(IndexInformation::indexName))
                    .collect(Collectors.toList());
            return new NodeInformation(nodePath, indices, state);
        } catch (IOException e) {
            throw new IndexerInformationParserException("Failed to list indices directories", e);
        }
    }

    @Nullable
    private StateFile getState(Path path, String stateFilePrefix, AtomicBoolean usedCompatibilityReader) {
        final Optional<StateFile> stateFile = findStateFile(path, stateFilePrefix)
                .map(file -> parseStateFile(file, usedCompatibilityReader));
        if (stateFile.isPresent()) {
            return stateFile.get();
        } else {
            LOG.warn("Couldn't find state file in directory " + path + ". This is unexpected but indexers can usually recover from this.");
            return null;
        }

    }

    private IndexInformation parseIndex(Path path, AtomicBoolean usedCompatibilityReader) {
        final String indexID = path.getFileName().toString();
        final StateFile state = getState(path, "state", usedCompatibilityReader);
        try (Stream<Path> shardDirs = Files.list(path)) {
            // Collect paths eagerly: the underlying DirectoryStream is not thread-safe
            final List<CompletableFuture<ShardInformation>> futures = shardDirs
                    .filter(Files::isDirectory)
                    .filter(p -> NUMERIC_DIR.matcher(p.getFileName().toString()).matches())
                    .filter(IndicesDirectoryParser::hasCommittedIndex)
                    .toList()
                    .stream()
                    .map(p -> CompletableFuture.supplyAsync(() -> getShardInformation(p, usedCompatibilityReader), executor))
                    .toList();
            final List<ShardInformation> shards = awaitAll(futures).stream()
                    .sorted(Comparator.comparing(ShardInformation::name))
                    .collect(Collectors.toList());
            return new IndexInformation(path, indexID, state, shards);
        } catch (IOException e) {
            throw new IndexerInformationParserException("Failed to parse shard information", e);
        }
    }
    
    /**
     * A shard that was created but never committed, e.g. because the node stopped during index creation or shard
     * recovery, holds only a write.lock and no segments_N file. Opensearch recovers such a shard from a peer or leaves
     * it unassigned, there is nothing to read from it, so it must not fail parsing of the whole directory.
     */
    private static boolean hasCommittedIndex(Path shardPath) {
        final Path indexDir = shardPath.resolve("index");
        if (!Files.isDirectory(indexDir)) {
            return false;
        }
        try (Stream<Path> files = Files.list(indexDir)) {
            final boolean committed = files.anyMatch(file -> file.getFileName().toString().startsWith(IndexFileNames.SEGMENTS + "_"));
            if (!committed) {
                LOG.warn("Shard {} contains no committed Lucene index, skipping it", shardPath);
            }
            return committed;
        } catch (IOException e) {
            throw new IndexerInformationParserException(f("Failed to list index files of shard %s", shardPath), e);
        }
    }

    private ShardStats readShardStats(Path path, AtomicBoolean usedCompatibilityReader) {
        try {
            return shardReader.read(path);
        } catch (IncompatibleIndexVersionException e) {
            LOG.debug("Shard {} can't be read by the current opensearch distribution, retrying with the "
                    + "compatibility distribution", path, e);
            final ShardStats stats = compatibilityShardReader.read(path);
            usedCompatibilityReader.set(true);
            return stats;
        }
    }

    /**
     * Same fallback as {@link #readShardStats(Path, AtomicBoolean)}, for the codec frame around state files.
     */
    private StateFile parseStateFile(Path file, AtomicBoolean usedCompatibilityReader) {
        try {
            return stateFileParser.parse(file);
        } catch (IndexerInformationParserException e) {
            LOG.debug("State file {} can't be read by the current opensearch distribution, retrying with the "
                    + "compatibility distribution", file, e);
            try {
                final StateFile stateFile = compatibilityStateFileParser.parse(file);
                usedCompatibilityReader.set(true);
                return stateFile;
            } catch (IndexerInformationParserException compatibilityException) {
                // Report the original failure, the retry is only extra context
                e.addSuppressed(compatibilityException);
                throw e;
            }
        }
    }

    private ShardInformation getShardInformation(Path path, AtomicBoolean usedCompatibilityReader) {
        // shardReader and getState are independent I/O operations — run them concurrently
        final CompletableFuture<ShardStats> statsFuture =
                CompletableFuture.supplyAsync(() -> readShardStats(path, usedCompatibilityReader), executor);
        final CompletableFuture<StateFile> stateFuture =
                CompletableFuture.supplyAsync(() -> getState(path, "state", usedCompatibilityReader), executor);
        awaitAllOf(statsFuture, stateFuture);
        final ShardStats shardStats = statsFuture.join();
        final StateFile state = stateFuture.join();
        return new ShardInformation(path, shardStats.documentsCount(), state, shardStats.minSegmentLuceneVersion());
    }

    private Optional<Path> findStateFile(Path stateDir, String stateFilePrefix) {
        final Path stateFilesDir = stateDir.resolve(STATE_DIR_NAME);
        if (!Files.isDirectory(stateFilesDir)) {
            // OpenSearch recreates a missing _state directory on startup, so treat it like a missing state file
            return Optional.empty();
        }
        try (Stream<Path> stateFiles = Files.list(stateFilesDir)) {
            return stateFiles
                    .filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().startsWith(stateFilePrefix))
                    .filter(file -> file.getFileName().toString().endsWith(STATE_FILE_EXTENSION))
                    .findFirst();
        } catch (IOException e) {
            throw new IndexerInformationParserException("Failed to list state file of index" + stateDir, e);
        }
    }

    private <T> List<T> awaitAll(List<CompletableFuture<T>> futures) {
        awaitAllOf(futures.toArray(CompletableFuture[]::new));
        return futures.stream().map(CompletableFuture::join).toList();
    }

    private void awaitAllOf(CompletableFuture<?>... futures) {
        try {
            CompletableFuture.allOf(futures).join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            throw e;
        }
    }
}
