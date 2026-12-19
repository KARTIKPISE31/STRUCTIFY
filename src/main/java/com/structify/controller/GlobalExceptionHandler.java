package com.structify.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.io.PrintWriter;
import java.io.StringWriter;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Value("${structify.show-error-details:false}")
    private boolean showErrorDetails;

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    public String handleMaxUploadSize(MaxUploadSizeExceededException ex, Model model) {
        model.addAttribute("errorTitle", "File Too Large");
        model.addAttribute("errorMessage", "Uploaded file exceeds the maximum allowed size (5 MB per file). Please upload a smaller image or document.");
        model.addAttribute("showDetails", false);
        return "error/error";
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public String handleException(Exception ex, Model model) {
        logger.error("Unhandled application error", ex);

        model.addAttribute("errorTitle", "Something Went Wrong");
        model.addAttribute("errorMessage", showErrorDetails
                ? (ex.getMessage() != null ? ex.getMessage() : ex.toString())
                : "An unexpected error occurred. Please try again or return to your dashboard.");
        model.addAttribute("showDetails", showErrorDetails);

        if (showErrorDetails) {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            ex.printStackTrace(pw);
            model.addAttribute("stackTrace", sw.toString());
        }

        return "error/error";
    }
}
