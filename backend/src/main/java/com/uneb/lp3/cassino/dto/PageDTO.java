package com.uneb.lp3.cassino.dto;

import java.util.List;

public record PageDTO<T>(List<T> content, long totalElements, int totalPages) {
}
