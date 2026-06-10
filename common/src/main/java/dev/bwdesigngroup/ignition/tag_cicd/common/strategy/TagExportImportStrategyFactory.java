package dev.bwdesigngroup.ignition.tag_cicd.common.strategy;

import dev.bwdesigngroup.ignition.tag_cicd.common.model.ExportMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Factory for creating TagExportImportStrategy instances based on ExportMode.
 *
 * <p>Strategies are held in a registry so version-divergent code can contribute additional modes at
 * startup. The three cross-version strategies are registered eagerly; {@link ExportMode#NATIVE} is
 * registered only by the 8.3 gateway hook, so on 8.1 it is absent from {@link
 * #getRegisteredModes()} and {@link #getStrategy(ExportMode)} rejects it.
 *
 * @author Keith Gamble
 */
public class TagExportImportStrategyFactory {
    private static final Logger logger =
            LoggerFactory.getLogger(TagExportImportStrategyFactory.class.getName());

    // Singleton pattern
    private static TagExportImportStrategyFactory instance;

    private final Map<ExportMode, Supplier<TagExportImportStrategy>> registry =
            new ConcurrentHashMap<>();

    private TagExportImportStrategyFactory() {
        // The cross-version strategies are always available.
        registerStrategy(ExportMode.SINGLE_FILE, SingleFileExportStrategy::new);
        registerStrategy(ExportMode.INDIVIDUAL_FILES, IndividualFilesExportStrategy::new);
        registerStrategy(ExportMode.STRUCTURED_FILES, StructuredFilesExportStrategy::new);
    }

    /**
     * Get the singleton instance of the factory.
     *
     * @return The singleton instance
     */
    public static synchronized TagExportImportStrategyFactory getInstance() {
        if (instance == null) {
            instance = new TagExportImportStrategyFactory();
        }
        return instance;
    }

    /**
     * Register a strategy supplier for an export mode. Used by version-specific code (e.g. the 8.3
     * gateway hook) to contribute modes that don't exist on every Ignition target.
     *
     * @param mode The export mode the strategy serves
     * @param supplier Produces a fresh strategy instance per request
     */
    public void registerStrategy(ExportMode mode, Supplier<TagExportImportStrategy> supplier) {
        logger.debug("Registering export strategy for mode: {}", mode.getCode());
        registry.put(mode, supplier);
    }

    /**
     * Get the appropriate strategy for the given export mode.
     *
     * @param mode The export mode
     * @return The corresponding strategy
     * @throws IllegalArgumentException if no strategy is registered for the mode (e.g. {@code
     *     native} on an Ignition 8.1 gateway)
     */
    public TagExportImportStrategy getStrategy(ExportMode mode) {
        logger.debug("Getting strategy for export mode: {}", mode.getDisplayName());

        Supplier<TagExportImportStrategy> supplier = registry.get(mode);
        if (supplier == null) {
            throw new IllegalArgumentException(
                    "Export mode '" + mode.getCode() + "' requires Ignition 8.3 or newer.");
        }
        return supplier.get();
    }

    /**
     * Get the appropriate strategy from a mode string.
     *
     * @param modeCode The export mode code
     * @return The corresponding strategy
     */
    public TagExportImportStrategy getStrategy(String modeCode) {
        return getStrategy(ExportMode.fromCode(modeCode));
    }

    /**
     * Get the export modes that currently have a registered strategy, in declaration order. Drives
     * the Designer export-mode dropdown so it is correct per Ignition target.
     *
     * @return The registered modes
     */
    public List<ExportMode> getRegisteredModes() {
        List<ExportMode> modes = new ArrayList<>();
        for (ExportMode mode : ExportMode.values()) {
            if (registry.containsKey(mode)) {
                modes.add(mode);
            }
        }
        return modes;
    }
}
