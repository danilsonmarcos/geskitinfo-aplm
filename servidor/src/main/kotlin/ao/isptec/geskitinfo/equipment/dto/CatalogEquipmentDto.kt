package ao.isptec.geskitinfo.equipment.dto

import ao.isptec.geskitinfo.equipment.domain.EquipmentStatus

/** Equipamento do catálogo. O estado diz ao técnico se o pode juntar a um pedido. */
data class CatalogEquipmentDto(
    val codigo: String,
    val tipo: String,
    val marca: String,
    val modelo: String,
    val numSerie: String,
    val acessorios: String?,
    val estado: EquipmentStatus,
)
