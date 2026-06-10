package dev.bwdesigngroup.ignition.tag_cicd.gateway.util;

import com.inductiveautomation.ignition.common.gson.JsonObject;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;

public class WebUtilities {

    public static JsonObject getBadRequestError(
            HttpServletResponse httpServletResponse, String message) {
        httpServletResponse.setStatus(400);
        JsonObject json = new JsonObject();
        json.addProperty("error", message);
        return json;
    }

    public static JsonObject getInternalServerErrorResponse(
            HttpServletResponse httpServletResponse, Exception e) {
        httpServletResponse.setStatus(500);
        JsonObject json = new JsonObject();
        json.addProperty("error", e.getMessage());
        json.addProperty("errorType", e.getClass().getName());

        StringWriter sw = new StringWriter();
        e.printStackTrace(new PrintWriter(sw));
        String stackTrace = sw.toString();
        json.addProperty("stackTrace", stackTrace);

        StackTraceElement[] stackTraceElements = e.getStackTrace();
        if (stackTraceElements.length > 0) {
            StackTraceElement topElement = stackTraceElements[0];
            json.addProperty("lineNumber", topElement.getLineNumber());
            json.addProperty("module", topElement.getClassName());
        }

        return json;
    }
}
