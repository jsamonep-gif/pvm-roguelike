package com.pvmroguelike.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Each path choice offers one SAFE and one RISKY task when possible.
 */
@Getter
@RequiredArgsConstructor
public enum TaskRisk
{
	SAFE("Safe"),
	RISKY("Risky");

	private final String displayName;
}
