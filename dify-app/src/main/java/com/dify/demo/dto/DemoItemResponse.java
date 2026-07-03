package com.dify.demo.dto;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DemoItemResponse {

    private Long id;
    private String name;
    private Integer status;
    private LocalDateTime createdAt;
}
