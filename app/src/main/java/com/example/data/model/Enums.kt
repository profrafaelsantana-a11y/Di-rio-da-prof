package com.example.data.model

enum class PeriodType(val count: Int, val label: String, val unitName: String) {
    BIMESTRE(4, "Bimestre", "Bimestre"),
    TRIMESTRE(3, "Trimestre", "Trimestre"),
    SEMESTRE(2, "Semestre", "Semestre");

    companion object {
        fun fromString(value: String): PeriodType =
            entries.firstOrNull { it.name == value } ?: TRIMESTRE
    }
}

enum class GradeCalcMethod(val label: String) {
    SUM("Somar notas das avaliações"),
    AVERAGE("Fazer média das avaliações");

    companion object {
        fun fromString(value: String): GradeCalcMethod =
            entries.firstOrNull { it.name == value } ?: AVERAGE
    }
}

enum class AttendanceStatus(val code: String, val label: String) {
    PRESENT("P", "Presença"),
    ABSENT("F", "Falta"),
    JUSTIFIED("J", "Justificada");

    fun next(): AttendanceStatus = when (this) {
        PRESENT -> ABSENT
        ABSENT -> JUSTIFIED
        JUSTIFIED -> PRESENT
    }

    companion object {
        fun fromCode(code: String): AttendanceStatus =
            entries.firstOrNull { it.code == code } ?: PRESENT
    }
}
