package dev.bwdesigngroup.ignition.tag_cicd.designer.rpc;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.bwdesigngroup.ignition.tag_cicd.common.TagCICDRPC;
import dev.bwdesigngroup.ignition.tag_cicd.common.constants.TagCICDConstants;
import com.inductiveautomation.ignition.client.gateway_interface.ModuleRPCFactory;

/**
 * Client for calling Gateway-scope methods via Ignition's RPC mechanism (8.1).
 * Uses ModuleRPCFactory.create() to create a dynamic proxy.
 */
public class GatewayRpcClient {
    private static final Logger logger = LoggerFactory.getLogger(GatewayRpcClient.class.getName());

    private volatile TagCICDRPC rpc;

    public void initialize() {
        try {
            rpc = ModuleRPCFactory.create(
                TagCICDConstants.MODULE_ID,
                TagCICDRPC.class
            );
            logger.info("Gateway RPC client initialized");
        } catch (Exception e) {
            logger.error("Failed to initialize Gateway RPC client", e);
        }
    }

    public TagCICDRPC getRpc() {
        if (rpc == null) {
            initialize();
        }
        if (rpc == null) {
            throw new IllegalStateException("Gateway RPC not available - module may not be installed on Gateway");
        }
        return rpc;
    }
}
