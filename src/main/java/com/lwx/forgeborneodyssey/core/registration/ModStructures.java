package com.lwx.forgeborneodyssey.core.registration;

import com.lwx.forgeborneodyssey.core.ForgeborneOdyssey;
import com.lwx.forgeborneodyssey.world.OpenPitMineRuinPiece;
import com.lwx.forgeborneodyssey.world.OpenPitMineRuinStructure;
import com.lwx.forgeborneodyssey.world.ShaftMineRuinPiece;
import com.lwx.forgeborneodyssey.world.ShaftMineRuinStructure;
import com.lwx.forgeborneodyssey.world.StoneWorkshopRemainsPiece;
import com.lwx.forgeborneodyssey.world.StoneWorkshopRemainsStructure;
import com.lwx.forgeborneodyssey.world.XiaCapitalPiece;
import com.lwx.forgeborneodyssey.world.XiaCapitalStructure;
import com.lwx.forgeborneodyssey.world.XiaVillagePiece;
import com.lwx.forgeborneodyssey.world.XiaVillageStructure;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import com.lwx.forgeborneodyssey.world.XiaDistrictPlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

public class ModStructures {
    public static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, ForgeborneOdyssey.MOD_ID);
    public static final RegistryObject<StructurePlacementType<XiaDistrictPlacement>> XIA_DISTRICT_PLACEMENT =
            PLACEMENTS.register("xia_district", () -> () -> XiaDistrictPlacement.CODEC);

    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, ForgeborneOdyssey.MOD_ID);

    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, ForgeborneOdyssey.MOD_ID);

    public static final RegistryObject<StructureType<OpenPitMineRuinStructure>> OPEN_PIT_MINE_RUIN =
            STRUCTURE_TYPES.register("open_pit_mine_ruin",
                    () -> () -> OpenPitMineRuinStructure.CODEC);

    public static final RegistryObject<StructurePieceType> OPEN_PIT_MINE_RUIN_PIECE =
            STRUCTURE_PIECE_TYPES.register("open_pit_mine_ruin_piece",
                    () -> OpenPitMineRuinPiece::new);

    public static final RegistryObject<StructureType<ShaftMineRuinStructure>> SHAFT_MINE_RUIN =
            STRUCTURE_TYPES.register("shaft_mine_ruin",
                    () -> () -> ShaftMineRuinStructure.CODEC);

    public static final RegistryObject<StructurePieceType> SHAFT_MINE_RUIN_PIECE =
            STRUCTURE_PIECE_TYPES.register("shaft_mine_ruin_piece",
                    () -> ShaftMineRuinPiece::new);

    public static final RegistryObject<StructureType<StoneWorkshopRemainsStructure>> STONE_WORKSHOP_REMAINS =
            STRUCTURE_TYPES.register("stone_workshop_remains",
                    () -> () -> StoneWorkshopRemainsStructure.CODEC);

    public static final RegistryObject<StructurePieceType> STONE_WORKSHOP_REMAINS_PIECE =
            STRUCTURE_PIECE_TYPES.register("stone_workshop_remains_piece",
                    () -> (context, tag) -> new StoneWorkshopRemainsPiece(context, tag));

    public static final RegistryObject<StructureType<XiaVillageStructure>> XIA_VILLAGE =
            STRUCTURE_TYPES.register("xia_village",
                    () -> () -> XiaVillageStructure.CODEC);

    public static final RegistryObject<StructurePieceType> XIA_VILLAGE_PIECE =
            STRUCTURE_PIECE_TYPES.register("xia_village_piece",
                    () -> (context, tag) -> new XiaVillagePiece(context, tag));

    public static final RegistryObject<StructureType<XiaCapitalStructure>> XIA_CAPITAL =
            STRUCTURE_TYPES.register("xia_capital",
                    () -> () -> XiaCapitalStructure.CODEC);

    public static final RegistryObject<StructurePieceType> XIA_CAPITAL_PIECE =
            STRUCTURE_PIECE_TYPES.register("xia_capital_piece",
                    () -> (context, tag) -> new XiaCapitalPiece(context, tag));
}