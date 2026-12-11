package com.medsdata.android

import org.json.JSONObject

internal data class Person(val id: Long, val name: String, val status: String, val remark: String) {
    companion object { fun from(j: JSONObject) = Person(j.long("id"), j.str("name"), j.str("status"), j.str("remark")) }
}
internal data class Drug(val id: Long, val name: String, val specification: String, val stockUnit: String,
                         val packUnit: String, val packSize: Double, val minStock: Double?, val status: String, val remark: String) {
    companion object { fun from(j: JSONObject) = Drug(j.long("id"), j.str("name"), j.str("specification"), j.str("stockUnit"),
        j.str("packUnit"), j.num("packSize"), if (j.isNull("minStock")) null else j.num("minStock"), j.str("status"), j.str("remark")) }
}
internal data class Dose(val drugId: Long, val drugName: String, val specification: String, val period: String,
                         val dose: Double, val doseUnit: String, val sortNo: Int, val remark: String) {
    companion object { fun from(j: JSONObject) = Dose(j.long("drugId"), j.str("drugName"), j.str("specification"), j.str("period"),
        j.num("dose"), j.str("doseUnit"), j.optInt("sortNo"), j.str("remark")) }
}
internal data class Period(val period: String, val label: String, val items: List<Dose>, val taken: Boolean,
                           val recordId: Long, val takenAt: String) {
    companion object { fun from(j: JSONObject) = Period(j.str("period"), j.str("label"), j.array("items").map(Dose::from),
        j.optBoolean("taken"), j.long("recordId"), j.str("takenAt")) }
}
internal data class PersonDay(val personId: Long, val personName: String, val planId: Long, val version: Int,
                              val periods: List<Period>) {
    companion object { fun from(j: JSONObject) = PersonDay(j.long("personId"), j.str("personName"), j.long("planId"),
        j.optInt("versionNo"), j.array("periods").map(Period::from)) }
}
internal data class Day(val date: String, val persons: List<PersonDay>) {
    companion object { fun from(j: JSONObject) = Day(j.str("date"), j.array("persons").map(PersonDay::from)) }
}
internal data class Stock(val drugId: Long, val name: String, val unit: String, val packUnit: String,
                          val packSize: Double, val quantity: Double, val min: Double?, val low: Boolean, val status: String) {
    companion object { fun from(j: JSONObject) = Stock(j.long("drugId"), j.str("drugName"), j.str("stockUnit"),
        j.str("packUnit"), j.num("packSize"), j.num("quantity"), if (j.isNull("minStock")) null else j.num("minStock"),
        j.optBoolean("low"), j.str("drugStatus")) }
}
internal data class DrugCoverage(val name: String, val quantity: Double, val dailyDose: Double,
                                 val unit: String, val days: Long?, val reason: String) {
    companion object { fun from(j: JSONObject) = DrugCoverage(j.str("drugName"), j.num("quantity"),
        j.num("dailyDose"), j.str("unit"), if (j.isNull("days")) null else j.long("days"), j.str("reason")) }
}
internal data class PersonCoverage(val name: String, val days: Long?, val reason: String,
                                   val drugs: List<DrugCoverage>) {
    companion object { fun from(j: JSONObject) = PersonCoverage(j.str("personName"),
        if (j.isNull("days")) null else j.long("days"), j.str("reason"), j.array("drugs").map(DrugCoverage::from)) }
}
internal data class Coverage(val date: String, val persons: List<PersonCoverage>) {
    companion object { fun from(j: JSONObject) = Coverage(j.str("date"), j.array("persons").map(PersonCoverage::from)) }
}
internal data class Record(val id: Long, val personId: Long, val planId: Long, val date: String, val period: String,
                           val takenAt: String, val status: String, val remark: String) {
    companion object { fun from(j: JSONObject) = Record(j.long("id"), j.long("personId"), j.long("planId"), j.str("takeDate"),
        j.str("period"), j.str("takenAt"), j.str("status"), j.str("remark")) }
}
internal data class Plan(val id: Long, val personId: Long, val version: Int, val from: String, val to: String,
                         val status: String, val remark: String, val items: List<Dose>) {
    companion object { fun from(j: JSONObject): Plan { val p = j.obj("plan"); return Plan(p.long("id"), p.long("personId"),
        p.optInt("versionNo"), p.str("effectiveFrom"), p.str("effectiveTo"), p.str("status"), p.str("remark"),
        j.array("items").map(Dose::from)) } }
}
internal fun pretty(value: Double): String = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
internal fun stockText(s: Stock): String {
    if (s.packSize <= 0 || s.packUnit.isBlank() || s.quantity < 0) return "${pretty(s.quantity)} ${s.unit}"
    val packs = (s.quantity / s.packSize).toLong()
    val loose = s.quantity - packs * s.packSize
    return buildList {
        if (packs > 0) add("$packs ${s.packUnit}")
        if (loose > 0.0001 || packs == 0L) add("${pretty(loose)} ${s.unit}")
    }.joinToString(" ")
}
