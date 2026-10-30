
package com.personal.ai.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/hello")
    public String hello() {
        return "나만의 AI 서버가 정상적으로 실행되었습니다!";
    }
}

