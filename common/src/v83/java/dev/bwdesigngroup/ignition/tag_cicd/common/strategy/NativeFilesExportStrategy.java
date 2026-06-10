package dev.bwdesigngroup.ignition.tag_cicd.common.strategy;

import com.inductiveautomation.ignition.common.gson.JsonArray;
import com.inductiveautomation.ignition.common.gson.JsonElement;
import com.inductiveautomation.ignition.common.gson.JsonObject;
import com.inductiveautomation.ignition.common.model.values.QualityCode;
import com.inductiveautomation.ignition.common.tags.TagUtilities;
import com.inductiveautomation.ignition.common.tags.config.CollisionPolicy;
import com.inductiveautomation.ignition.common.tags.config.TagConfigurationModel;
import com.inductiveautomation.ignition.common.tags.model.TagPath;
import com.inductiveautomation.ignition.common.tags.paths.BasicTagPath;
import com.inductiveautomation.ignition.gateway.tags.model.GatewayTagManager;
import dev.bwdesigngroup.ignition.tag_cicd.common.model.ExportMode;
import dev.bwdesigngroup.ignition.tag_cicd.common.model.UdtInstanceMode;
import dev.bwdesigngroup.ignition.tag_cicd.common.util.FileUtilities;
import dev.bwdesigngroup.ignition.tag_cicd.common.util.TagConfigUtilities;
import dev.bwdesigngroup.ignition.tag_cicd.common.util.TagExportUtilities;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Strategy that exports/imports tags in Ignition 8.3's native file-watched resource layout.
 *
 * <p>Each folder is written as bare-array {@code tags.json} (regular tags) and {@code udts.json}
 * (UDT instances, or UDT definitions in the type tree) plus a {@code unary-resource.json} sidecar
 * that lists the resource files present. Output is rooted at {@code <filePath>/<provider>/} and the
 * UDT-definition tree carries no {@code _types_} path segment (it maps to a sibling {@code
 * tag-type-definition/} directory on disk). One strategy invocation handles one tree; the two
 * parallel trees come from two config entries (one rooted at {@code tag-definition/}, one at {@code
 * tag-type-definition/} via {@code baseTagPath="_types_"}).
 *
 * <p>This strategy is 8.3-only and is registered by the 8.3 gateway hook; the 8.1 source set ships
 * no equivalent.
 *
 * <p>NOTE: the {@code unary-resource.json} shape below mirrors the documented 8.3 format; field
 * order/values are reconciled against a live 8.3 gateway during verification.
 *
 * @author Keith Gamble
 */
public class NativeFilesExportStrategy implements TagExportImportStrategy {
    private static final Logger logger =
            LoggerFactory.getLogger(NativeFilesExportStrategy.class.getName());

    private static final String TAGS_FILE_NAME = "tags.json";
    private static final String UDTS_FILE_NAME = "udts.json";
    private static final String UNARY_RESOURCE_FILE_NAME = "unary-resource.json";
    private static final String TYPES_FOLDER = "_types_";

    @Override
    public void exportTagsToDisk(
            GatewayTagManager tagManager,
            String provider,
            String baseTagPath,
            boolean recursive,
            boolean localPropsOnly,
            String filePath,
            boolean deleteExisting,
            boolean excludeUdtDefinitions,
            UdtInstanceMode udtInstanceMode)
            throws IOException {
        try {
            logger.info(
                    "Exporting tags in native format: provider={}, baseTagPath={}, filePath={}, deleteExisting={}",
                    provider,
                    baseTagPath,
                    filePath,
                    deleteExisting);

            TagConfigurationModel tagConfigurationModel =
                    TagConfigUtilities.getTagConfigurationModel(
                            tagManager, provider, baseTagPath, recursive, localPropsOnly);

            JsonObject tagsJson = TagExportUtilities.convertToJsonObject(tagConfigurationModel);
            TagExportUtilities.filterUdtInstanceMembers(tagsJson, udtInstanceMode);
            if (excludeUdtDefinitions) {
                tagsJson = TagExportUtilities.removeUdtDefinitions(tagsJson);
            }

            String providerRoot = stripTrailingSlash(filePath) + "/" + provider;
            File rootDir = new File(providerRoot);
            if (!rootDir.exists() && !rootDir.mkdirs()) {
                throw new IOException("Failed to create directory: " + rootDir.getAbsolutePath());
            }

            if (deleteExisting) {
                logger.info("Cleaning existing native files in directory: {}", providerRoot);
                FileUtilities.cleanNativeFilesDirectory(providerRoot);
            }

            JsonArray rootTags =
                    tagsJson.has("tags") ? tagsJson.getAsJsonArray("tags") : new JsonArray();
            exportFolder(spliceTypesFolder(rootTags), providerRoot);
            logger.info("Successfully exported tags in native format to: {}", providerRoot);
        } catch (Exception e) {
            logger.error("Error exporting tags in native format: {}", e.getMessage(), e);
            throw new IOException("Failed to export tags in native format: " + e.getMessage(), e);
        }
    }

    /**
     * On disk the type tree has no {@code _types_} segment. If a top-level {@code _types_} folder
     * is present (how the configuration model exposes UDT definitions), splice its children into
     * the root so they land directly under the provider directory. UDT definitions only ever appear
     * in a single root-level {@code _types_} folder, so this is needed at the root only.
     */
    private JsonArray spliceTypesFolder(JsonArray rootTags) {
        JsonArray effective = new JsonArray();
        for (JsonElement element : rootTags) {
            JsonObject tag = element.getAsJsonObject();
            if (TYPES_FOLDER.equals(tag.get("name").getAsString())
                    && "Folder".equals(tag.get("tagType").getAsString())) {
                if (tag.has("tags")) {
                    for (JsonElement child : tag.getAsJsonArray("tags")) {
                        effective.add(child);
                    }
                }
            } else {
                effective.add(tag);
            }
        }
        return effective;
    }

    private void exportFolder(JsonArray tags, String folderPath) throws IOException {
        File dir = new File(folderPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create directory: " + dir.getAbsolutePath());
        }

        JsonArray regularTags = new JsonArray();
        JsonArray udtTags = new JsonArray();

        for (JsonElement element : tags) {
            JsonObject tag = element.getAsJsonObject();
            String tagType = tag.get("tagType").getAsString();
            String tagName = tag.get("name").getAsString();

            if ("Folder".equals(tagType)) {
                JsonArray children = tag.has("tags") ? tag.getAsJsonArray("tags") : new JsonArray();
                exportFolder(children, folderPath + "/" + tagName);
            } else if ("UdtInstance".equals(tagType) || "UdtType".equals(tagType)) {
                udtTags.add(tag);
            } else {
                regularTags.add(tag);
            }
        }

        // Write the resource files first, then the unary-resource.json sidecar last: Ignition's
        // file-watcher keys on the sidecar, so it should appear only once tags/udts are fully on
        // disk. All writes are atomic (see FileUtilities.saveJsonArrayToFile).
        List<String> filesPresent = new ArrayList<>();
        if (regularTags.size() > 0) {
            FileUtilities.saveJsonArrayToFile(regularTags, folderPath + "/" + TAGS_FILE_NAME);
            filesPresent.add(TAGS_FILE_NAME);
        }
        if (udtTags.size() > 0) {
            FileUtilities.saveJsonArrayToFile(udtTags, folderPath + "/" + UDTS_FILE_NAME);
            filesPresent.add(UDTS_FILE_NAME);
        }
        Collections.sort(filesPresent);
        writeUnaryResource(folderPath, filesPresent);
    }

    private void writeUnaryResource(String folderPath, List<String> filesPresent)
            throws IOException {
        JsonObject unary = new JsonObject();
        unary.addProperty("scope", "G");
        unary.addProperty("version", 1);
        unary.addProperty("restricted", false);
        unary.addProperty("overridable", true);
        JsonArray files = new JsonArray();
        for (String fileName : filesPresent) {
            files.add(fileName);
        }
        unary.add("files", files);
        JsonObject attributes = new JsonObject();
        attributes.add("config", new JsonObject());
        unary.add("attributes", attributes);

        // Preserve the canonical key order (scope, version, restricted, overridable, files,
        // attributes) the gateway itself writes — alphabetical sorting here would churn the diff
        // every time Ignition rewrites the sidecar.
        FileUtilities.saveJsonPreservingKeyOrder(
                unary, folderPath + "/" + UNARY_RESOURCE_FILE_NAME);
    }

    @Override
    public JsonObject importTagsFromSource(
            GatewayTagManager tagManager,
            String provider,
            String baseTagPath,
            String sourcePath,
            String collisionPolicy)
            throws IOException {
        JsonObject responseObject = new JsonObject();
        JsonObject createdTags = new JsonObject();
        JsonObject deletedTags = new JsonObject();

        logger.info(
                "Importing tags from native format: provider={}, baseTagPath={}, sourcePath={}, collisionPolicy={}",
                provider,
                baseTagPath,
                sourcePath,
                collisionPolicy);

        // Native export roots output at <sourcePath>/<provider>/. Tolerate sourcePath already being
        // the provider directory.
        String providerRoot = stripTrailingSlash(sourcePath) + "/" + provider;
        File rootDir = new File(providerRoot);
        if (!rootDir.exists() || !rootDir.isDirectory()) {
            providerRoot = sourcePath;
            rootDir = new File(providerRoot);
            if (!rootDir.exists() || !rootDir.isDirectory()) {
                throw new IOException("Source path is not a valid directory: " + sourcePath);
            }
        }

        boolean deleteTags = "d".equalsIgnoreCase(collisionPolicy);
        CollisionPolicy policy =
                CollisionPolicy.fromString(
                        deleteTags ? "o" : (collisionPolicy.isEmpty() ? "a" : collisionPolicy));

        if (deleteTags) {
            logger.info("Deleting existing tags at {}/{}", provider, baseTagPath);
            try {
                TagPath tagPath =
                        new BasicTagPath(
                                provider,
                                baseTagPath.isEmpty()
                                        ? List.of()
                                        : List.of(baseTagPath.split("/")));
                TagConfigurationModel baseTagsConfig =
                        TagConfigUtilities.getTagConfigurationModel(
                                tagManager, provider, baseTagPath, true, false);
                List<QualityCode> deletedQualityCodes =
                        TagConfigUtilities.deleteTagsInConfigurationModel(
                                tagManager, provider, tagPath, baseTagsConfig);
                deletedTags.add(
                        baseTagPath,
                        TagConfigUtilities.convertQualityCodesToArray(deletedQualityCodes));
            } catch (Exception e) {
                logger.error("Failed to delete existing tags: {}", e.getMessage(), e);
                throw new IOException("Failed to delete existing tags: " + e.getMessage(), e);
            }
        }

        try {
            importNativeFiles(tagManager, provider, baseTagPath, providerRoot, policy, createdTags);
        } catch (Exception e) {
            logger.error("Failed to import tags from native format: {}", e.getMessage(), e);
            throw new IOException("Failed to import tags from native format: " + e.getMessage(), e);
        }

        TagConfigUtilities.addQualityCodesToJsonObject(responseObject, deletedTags, "deleted_tags");
        TagConfigUtilities.addQualityCodesToJsonObject(responseObject, createdTags, "created_tags");
        return responseObject;
    }

    private void importNativeFiles(
            GatewayTagManager tagManager,
            String provider,
            String baseTagPath,
            String dirPath,
            CollisionPolicy policy,
            JsonObject createdTags)
            throws IOException {
        List<String> pathComponents = new ArrayList<>();
        if (!baseTagPath.isEmpty()) {
            pathComponents.addAll(List.of(baseTagPath.split("/")));
        }
        TagPath basePath = new BasicTagPath(provider, pathComponents);

        // Import UDT instances/definitions before regular tags so dependencies resolve.
        File udtsFile = new File(dirPath, UDTS_FILE_NAME);
        if (udtsFile.exists() && udtsFile.isFile()) {
            String content = wrapBareArray(udtsFile);
            List<QualityCode> qualityCodes =
                    tagManager.importTagsAsync(basePath, content, "json", policy).join();
            createdTags.add(
                    basePath.toString() + "/udts",
                    TagConfigUtilities.convertQualityCodesToArray(qualityCodes));
        }

        File tagsFile = new File(dirPath, TAGS_FILE_NAME);
        if (tagsFile.exists() && tagsFile.isFile()) {
            String content = wrapBareArray(tagsFile);
            List<QualityCode> qualityCodes =
                    tagManager.importTagsAsync(basePath, content, "json", policy).join();
            createdTags.add(
                    basePath.toString() + "/tags",
                    TagConfigUtilities.convertQualityCodesToArray(qualityCodes));
        }

        try (Stream<Path> paths = Files.list(Paths.get(dirPath))) {
            List<Path> subdirectories =
                    paths.filter(Files::isDirectory).collect(Collectors.toList());
            for (Path subdirectory : subdirectories) {
                String folderName = subdirectory.getFileName().toString();
                String childPath =
                        baseTagPath.isEmpty() ? folderName : baseTagPath + "/" + folderName;
                importNativeFiles(
                        tagManager,
                        provider,
                        childPath,
                        subdirectory.toString(),
                        policy,
                        createdTags);
            }
        }
    }

    /**
     * Reads a native resource file and returns the {@code {"tags": [...]}} form expected by {@code
     * importTagsAsync}. Accepts a bare top-level array (native layout) or an already-wrapped
     * object.
     */
    private String wrapBareArray(File file) throws IOException {
        String content = new String(Files.readAllBytes(file.toPath()));
        JsonElement parsed = TagUtilities.stringToJson(content);
        if (parsed.isJsonObject() && parsed.getAsJsonObject().has("tags")) {
            return content;
        }
        JsonObject wrapper = new JsonObject();
        wrapper.add("tags", parsed.isJsonArray() ? parsed.getAsJsonArray() : new JsonArray());
        return wrapper.toString();
    }

    private static String stripTrailingSlash(String path) {
        return path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    @Override
    public ExportMode getExportMode() {
        return ExportMode.NATIVE;
    }
}
