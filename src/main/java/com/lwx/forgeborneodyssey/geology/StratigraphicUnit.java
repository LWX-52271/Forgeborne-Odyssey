package com.lwx.forgeborneodyssey.geology;

public record StratigraphicUnit(
    String name,
    RockClass primaryRock,
    RockClass secondaryRock,
    float secondaryProbability,
    float meanThickness,
    float thicknessVariation,
    DepositionalEnvironment depoEnv,
    String thicknessReason,
    boolean isUnconformable,
    UnconformityType unconformityType
) {

    public StratigraphicUnit(String name, RockClass primaryRock, RockClass secondaryRock,
            float secondaryProbability, float meanThickness, float thicknessVariation,
            DepositionalEnvironment depoEnv, String thicknessReason) {
        this(name, primaryRock, secondaryRock, secondaryProbability,
             meanThickness, thicknessVariation, depoEnv, thicknessReason,
             false, UnconformityType.NONE);
    }
}