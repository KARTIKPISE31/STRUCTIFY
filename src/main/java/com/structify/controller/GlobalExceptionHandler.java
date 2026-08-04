package com.structify.controller;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import java.io.PrintWriter;
import java.io.StringWriter;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public String handleException(Exception ex, Model model) {
        // Log to console stdout/stderr
        System.err.println("=== EXCEPTION INTERCEPTED BY GLOBAL HANDLER ===");
        ex.printStackTrace();

        // Pass message and trace to view
        model.addAttribute("exceptionMessage", ex.getMessage() != null ? ex.getMessage() : ex.toString());
        
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        ex.printStackTrace(pw);
        model.addAttribute("stackTrace", sw.toString());

        return "error/debug-error";
    }
}
