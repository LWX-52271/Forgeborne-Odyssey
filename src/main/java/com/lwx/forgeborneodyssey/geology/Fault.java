package com.lwx.forgeborneodyssey.geology;

record Fault(
    FaultType type,
    float strike,
    float dipAngle,
    float displacement,
    float zoneWidth,
    float centerX,
    float centerZ
) {}