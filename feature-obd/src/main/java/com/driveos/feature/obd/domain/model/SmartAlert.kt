package com.driveos.feature.obd.domain.model

enum class AlertSeverity(val label: String) {
    WARNING("Atenção"),
    CRITICAL("Crítico")
}

enum class AlertType(
    val label: String,
    val description: String
) {
    COOLANT_HIGH(
        label = "Temperatura alta (aviso)",
        description = "Aviso quando a água atinge o limite configurado."
    ),
    COOLANT_CRITICAL(
        label = "Superaquecimento crítico",
        description = "Alerta crítico de temperatura elevada do motor."
    ),
    ALTERNATOR_FAILURE(
        label = "Falha de alternador (voltagem baixa)",
        description = "Tensão abaixo de 13,0 V com motor ligado."
    ),
    OVERVOLTAGE(
        label = "Sobrecarga elétrica (voltagem alta)",
        description = "Tensão acima de 15,0 V."
    ),
    LOW_BATTERY_OFF(
        label = "Bateria fraca (motor desligado)",
        description = "Tensão abaixo de 11,8 V com motor parado."
    ),
    COLD_ENGINE_HIGH_RPM(
        label = "Motor frio em giro alto (RPM)",
        description = "Rotação elevada antes do motor aquecer."
    ),
    MIL_ACTIVE(
        label = "Luz da injeção acesa (MIL / DTC)",
        description = "Falha registrada na ECU do veículo."
    )
}

data class ActiveAlert(
    val type: AlertType,
    val severity: AlertSeverity,
    val title: String,
    val message: String,
    val metricBadge: String,
    val triggeredAtMs: Long,
    val isSilenced: Boolean = false
)
