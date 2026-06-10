package dev.bwdesigngroup.ignition.tag_cicd.gateway;

import com.inductiveautomation.ignition.common.gson.Gson;
import com.inductiveautomation.ignition.common.gson.GsonBuilder;
import com.inductiveautomation.ignition.common.gson.JsonArray;
import com.inductiveautomation.ignition.common.gson.JsonElement;
import com.inductiveautomation.ignition.common.gson.JsonObject;
import com.inductiveautomation.ignition.common.gson.JsonParser;
import com.inductiveautomation.ignition.common.licensing.LicenseState;
import com.inductiveautomation.ignition.gateway.dataroutes.RouteGroup;
import com.inductiveautomation.ignition.gateway.model.AbstractGatewayModuleHook;
import com.inductiveautomation.ignition.gateway.model.GatewayContext;
import com.inductiveautomation.ignition.gateway.rpc.GatewayRpcImplementation;
import dev.bwdesigngroup.ignition.tag_cicd.common.TagCICDRPC;
import dev.bwdesigngroup.ignition.tag_cicd.common.constants.TagCICDConstants;
import dev.bwdesigngroup.ignition.tag_cicd.common.model.ExportMode;
import dev.bwdesigngroup.ignition.tag_cicd.common.strategy.NativeFilesExportStrategy;
import dev.bwdesigngroup.ignition.tag_cicd.common.strategy.TagExportImportStrategyFactory;
import dev.bwdesigngroup.ignition.tag_cicd.common.util.TagConfigUtilities;
import dev.bwdesigngroup.ignition.tag_cicd.common.util.TagImportUtilities;
import dev.bwdesigngroup.ignition.tag_cicd.gateway.web.routes.TagConfigRoutes;
import dev.bwdesigngroup.ignition.tag_cicd.gateway.web.routes.TagDeleteRoutes;
import dev.bwdesigngroup.ignition.tag_cicd.gateway.web.routes.TagExportRoutes;
import dev.bwdesigngroup.ignition.tag_cicd.gateway.web.routes.TagImportRoutes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TagCICDGatewayHook extends AbstractGatewayModuleHook {

    private final Logger logger = LoggerFactory.getLogger(getClass());
    public static GatewayContext context;
    private TagCICDRPCHandler rpcHandler;

    @Override
    public void setup(GatewayContext context) {
        logger.info("Setting up TagCICDGatewayHook");
        TagCICDGatewayHook.context = context;
    }

    @Override
    public void startup(LicenseState activationState) {
        logger.info("Starting up TagCICDGatewayHook");
        rpcHandler = new TagCICDRPCHandler(context);
        // The native 8.3 resource layout only exists on 8.3, so register it here rather than in the
        // cross-version factory. On 8.1 the mode stays unregistered and is rejected.
        TagExportImportStrategyFactory.getInstance()
                .registerStrategy(ExportMode.NATIVE, NativeFilesExportStrategy::new);
        seedDefaultConfigIfAbsent();
        performInitialTagImport();
    }

    /**
     * Seeds a default {@code export-config.json} mapping the two native 8.3 resource trees when no
     * config exists yet. The entries are inert ({@code autoImport=false}) so first boot performs no
     * import; they exist as a teaching default and a ready target for Designer/CI triggers.
     * Strictly non-destructive — an existing config is never overwritten.
     */
    private void seedDefaultConfigIfAbsent() {
        Path configPath = Paths.get(TagCICDConstants.CONFIG_FILE_PATH);
        if (Files.exists(configPath)) {
            return;
        }
        try {
            JsonArray config = new JsonArray();
            config.add(
                    buildNativeConfigEntry(
                            "", "data/config/resources/core/ignition/tag-definition", true));
            config.add(
                    buildNativeConfigEntry(
                            "_types_",
                            "data/config/resources/core/ignition/tag-type-definition",
                            false));

            if (configPath.getParent() != null) {
                Files.createDirectories(configPath.getParent());
            }
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            Files.write(configPath, gson.toJson(config).getBytes(StandardCharsets.UTF_8));
            logger.info(
                    "Seeded default 8.3 native export-config.json at {}",
                    configPath.toAbsolutePath());
        } catch (Exception e) {
            logger.error("Failed to seed default export-config.json", e);
        }
    }

    private JsonObject buildNativeConfigEntry(
            String baseTagPath, String sourcePath, boolean excludeUdtDefinitions) {
        JsonObject entry = new JsonObject();
        entry.addProperty("provider", "default");
        entry.addProperty("baseTagPath", baseTagPath);
        entry.addProperty("sourcePath", sourcePath);
        entry.addProperty("collisionPolicy", "o");
        entry.addProperty("exportMode", ExportMode.NATIVE.getCode());
        if (excludeUdtDefinitions) {
            entry.addProperty("excludeUdtDefinitions", true);
        }
        entry.addProperty("autoImport", false);
        return entry;
    }

    private void performInitialTagImport() {
        Path configPath = Paths.get(TagCICDConstants.CONFIG_FILE_PATH);
        if (!Files.exists(configPath)) {
            logger.info(
                    "No export-config.json found at "
                            + configPath.toAbsolutePath()
                            + ", skipping initial import.");
            return;
        }

        try {
            String configContent = new String(Files.readAllBytes(configPath));
            JsonArray configArray = new JsonParser().parse(configContent).getAsJsonArray();

            for (JsonElement element : configArray) {
                JsonObject config = element.getAsJsonObject();
                String sourcePath = config.get("sourcePath").getAsString();
                String provider = config.get("provider").getAsString();
                String baseTagPath = config.get("baseTagPath").getAsString();
                String collisionPolicy = config.get("collisionPolicy").getAsString();
                String exportMode = config.get("exportMode").getAsString();

                // autoImport (default true) lets a profile opt out of startup import entirely, e.g.
                // so it can coexist with Ignition 8.3's own native tag file watcher.
                boolean autoImport =
                        !config.has("autoImport") || config.get("autoImport").getAsBoolean();
                if (!autoImport) {
                    logger.info(
                            "Skipping startup import for provider "
                                    + provider
                                    + " and path '"
                                    + baseTagPath
                                    + "' because autoImport is false");
                    continue;
                }

                boolean skipStartupImportIfTagsExist =
                        config.has("skipStartupImportIfTagsExist")
                                && config.get("skipStartupImportIfTagsExist").getAsBoolean();

                logger.info(
                        "Processing config for provider "
                                + provider
                                + " with baseTagPath '"
                                + baseTagPath
                                + "', skipStartupImportIfTagsExist="
                                + skipStartupImportIfTagsExist);

                if (skipStartupImportIfTagsExist) {
                    boolean tagsExist =
                            TagConfigUtilities.tagsExistInPath(
                                    context.getTagManager(), provider, baseTagPath);
                    logger.info(
                            "Tags exist check for provider "
                                    + provider
                                    + " path '"
                                    + baseTagPath
                                    + "': "
                                    + tagsExist);
                    if (tagsExist) {
                        logger.info(
                                "Skipping import for provider "
                                        + provider
                                        + " and path "
                                        + baseTagPath
                                        + " because tags already exist and skipStartupImportIfTagsExist is true");
                        continue;
                    } else {
                        logger.info(
                                "No existing tags found in provider "
                                        + provider
                                        + " path '"
                                        + baseTagPath
                                        + "', proceeding with import");
                    }
                }

                logger.info("Importing tags from " + sourcePath + " to provider " + provider);
                JsonObject result =
                        TagImportUtilities.importTagsFromSource(
                                context.getTagManager(),
                                provider,
                                baseTagPath,
                                sourcePath,
                                collisionPolicy,
                                exportMode);
                logger.info("Import result: " + result.toString());
            }
        } catch (Exception e) {
            logger.error(
                    "Failed to perform initial tag import from " + configPath.toAbsolutePath(), e);
        }
    }

    @Override
    public void shutdown() {
        logger.info("Shutting down TagCICDGatewayHook");
    }

    @Override
    public void mountRouteHandlers(RouteGroup routes) {
        logger.info("Mounting route handlers for TagCICDGatewayHook");
        new TagExportRoutes(context, routes).mountRoutes();
        new TagImportRoutes(context, routes).mountRoutes();
        new TagDeleteRoutes(context, routes).mountRoutes();
        new TagConfigRoutes(context, routes).mountRoutes();
    }

    @Override
    public Optional<GatewayRpcImplementation> getRpcImplementation() {
        return Optional.of(GatewayRpcImplementation.of(TagCICDRPC.SERIALIZER, rpcHandler));
    }

    @Override
    public boolean isFreeModule() {
        return true;
    }
}
