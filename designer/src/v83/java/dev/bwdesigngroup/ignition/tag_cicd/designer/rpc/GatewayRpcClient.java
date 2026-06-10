package dev.bwdesigngroup.ignition.tag_cicd.designer.rpc;

import com.inductiveautomation.ignition.client.gateway_interface.GatewayConnection;
import dev.bwdesigngroup.ignition.tag_cicd.common.TagCICDRPC;
import dev.bwdesigngroup.ignition.tag_cicd.common.constants.TagCICDConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client for calling Gateway-scope methods via Ignition's RPC mechanism (8.3+). Uses
 * GatewayConnection.getRpcInterface() with the ProtoRpcSerializer defined on the TagCICDRPC
 * interface.
 */
public class GatewayRpcClient {
    private static final Logger logger = LoggerFactory.getLogger(GatewayRpcClient.class.getName());
    private static final int DEFAULT_TIMEOUT_MS = 120_000;

    private volatile TagCICDRPC rpc;

    public void initialize() {
        try {
            rpc =
                    GatewayConnection.getRpcInterface(
                            TagCICDRPC.SERIALIZER,
                            TagCICDConstants.MODULE_ID,
                            TagCICDRPC.class,
                            DEFAULT_TIMEOUT_MS);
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
            throw new IllegalStateException(
                    "Gateway RPC not available - module may not be installed on Gateway");
        }
        return rpc;
    }
}
