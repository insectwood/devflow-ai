package com.insectwood.devflow.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Screen URLs opened directly get the SPA. Each slice adds its own paths explicitly. */
@Controller
public class SpaController {

    @GetMapping({"/login", "/projects/{id}", "/projects/{id}/requirements",
            "/projects/{id}/agent-runs"})
    String index() {
        return "forward:/index.html";
    }
}
