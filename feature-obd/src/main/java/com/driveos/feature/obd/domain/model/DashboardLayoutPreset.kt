package com.driveos.feature.obd.domain.model

enum class DashboardLayoutPreset(
    val label: String,
    val description: String,
    val slotCount: Int
) {
    CLUSTER(
        label = "Cluster Principal",
        description = "2 mostradores hero + 4 cartões de telemetria",
        slotCount = 6
    ),
    TECH_GRID(
        label = "Grade Técnica",
        description = "8 cartões limpos de leitura rápida",
        slotCount = 8
    ),
    MINIMAL_ROAD(
        label = "Minimalista Estrada",
        description = "4 métricas essenciais com fonte gigante",
        slotCount = 4
    )
}
