package com.penguiniq.ai.data

/*
 * Syllabus.kt — verbatim MSBSHSE (HSC) Class 11 Science chapter corpus (roadmap task 3.2).
 * Ported verbatim from data.js SUBJECTS. Chapter number = list order (display only).
 * Notes from data.js preserved: Maths 2 supplied in ALL-CAPS → title-cased for UI
 * cohesion; "States of Matter :" stray space and "Probability " trailing space trimmed;
 * everything else verbatim.
 */
object Syllabus {
    val SUBJECTS: Map<String, List<String>> = mapOf(
        "Physics" to listOf(
            "Units and Measurements", "Mathematical Methods", "Motion in a Plane", "Laws of Motion",
            "Gravitation", "Mechanical Properties of Solids", "Thermal Properties of Matter", "Sound",
            "Optics", "Electrostatics", "Electric Current Through Conductors", "Magnetism",
            "Electromagnetic Waves and Communication System", "Semiconductors",
        ),
        "Chemistry" to listOf(
            "Some Basic Concepts of Chemistry", "Introduction to Analytical Chemistry", "Some Analytical Techniques",
            "Structure of Atom", "Chemical Bonding", "Redox Reactions", "Modern Periodic Table",
            "Elements of Groups 1 and Group 2", "Elements of Groups 13, 14 and 15",
            "States of Matter: Gaseous and Liquid States", "Adsorption and Colloids", "Chemical Equilibrium",
            "Nuclear chemistry and radioactivity", "Basic Principles of Organic Chemistry", "Hydrocarbons",
            "Chemistry in Everyday Life",
        ),
        "Maths 1" to listOf(
            "Angle and its measurement", "Trigonometry - 1", "Trigonometry - II", "Determinants and Matrices",
            "Straight Line", "Circle", "Conic sections", "Measures of Dispersion", "Probability",
        ),
        "Maths 2" to listOf(
            "Complex Numbers", "Sequences and Series", "Permutations and Combinations",
            "Method of Induction and Binomial Theorem", "Sets and Relations", "Functions",
            "Limits", "Continuity", "Differentiation",
        ),
        "Biology" to listOf(
            "Living World", "Systematics of Living Organisms", "Kingdom Plantae", "Kingdom Animalia",
            "Cell Structure And Organization", "Biomolecules", "Cell Division", "Plant Tissues and Anatomy",
            "Morphology of Flowering Plants", "Animal Tissue", "Study of Animal Type - Cockroach",
            "Photosynthesis", "Respiration and Energy Transfer", "Human Nutrition",
            "Excretion and Osmoregulation", "Skeleton and Movements",
        ),
    )
}
