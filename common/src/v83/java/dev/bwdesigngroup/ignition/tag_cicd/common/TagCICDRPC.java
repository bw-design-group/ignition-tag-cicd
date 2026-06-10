package dev.bwdesigngroup.ignition.tag_cicd.common;

import com.inductiveautomation.ignition.common.rpc.RpcInterface;
import com.inductiveautomation.ignition.common.rpc.RpcSerializer;
import com.inductiveautomation.ignition.common.rpc.proto.ProtoRpcSerializer;

@RpcInterface(packageId = "dev.bwdesigngroup.ignition.tag_cicd")
public interface TagCICDRPC {

    RpcSerializer SERIALIZER = ProtoRpcSerializer.newBuilder().build();

    String exportTags(
            String provider,
            String baseTagPath,
            String filePath,
            boolean recursive,
            boolean localPropsOnly,
            String exportMode,
            boolean deleteExisting,
            boolean excludeUdtDefinitions,
            String udtInstanceMode);

    String importTags(
            String provider,
            String baseTagPath,
            String sourcePath,
            String collisionPolicy,
            String exportMode);

    String exportTagsFromConfig();

    String importTagsFromConfig();

    String getTagConfig();

    String getExportModes();

    String getTagProviders();

    String saveTagConfig(String configJson);

    String getInstallDirectory();

    String exportTagsToJson(
            String provider, String baseTagPath, boolean recursive, boolean localPropsOnly);

    String performSelectiveExport(
            String provider,
            String baseTagPath,
            String targetFilePath,
            String exportMode,
            boolean excludeUdtDefinitions,
            String configBaseTagPath);
}
