package com.harsh.workout.core

val muscles = listOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core")
val equipmentTypes = listOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight", "Other")

/** The exercises a new install starts with. */
fun exerciseLibrary(): List<Exercise> {
    val list = ArrayList<Exercise>()
    fun add(muscle: String, equipment: String, vararg names: String, kind: Kind = Kind.WEIGHTED) {
        names.forEach { list.add(Exercise(list.size + 1L, it, equipment, muscle, kind)) }
    }
    add("Chest", "Barbell", "Bench Press", "Incline Bench Press")
    add("Chest", "Dumbbell", "DB Bench Press", "Incline DB Press", "DB Fly")
    add("Chest", "Cable", "Cable Fly")
    add("Chest", "Machine", "Chest Press Machine", "Pec Deck")
    add("Chest", "Bodyweight", "Dips", "Push-up", kind = Kind.BODYWEIGHT)
    add("Back", "Barbell", "Barbell Row", "Deadlift")
    add("Back", "Dumbbell", "Dumbbell Row")
    add("Back", "Cable", "Lat Pulldown", "Seated Cable Row")
    add("Back", "Machine", "T-Bar Row")
    add("Back", "Bodyweight", "Pull-up", "Chin-up", kind = Kind.BODYWEIGHT)
    add("Legs", "Barbell", "Back Squat", "Front Squat", "Romanian Deadlift", "Hip Thrust")
    add("Legs", "Dumbbell", "Bulgarian Split Squat", "Walking Lunge")
    add("Legs", "Machine", "Leg Press", "Leg Extension", "Leg Curl", "Standing Calf Raise")
    add("Shoulders", "Barbell", "Overhead Press")
    add("Shoulders", "Dumbbell", "Arnold Press", "DB Shoulder Press", "Lateral Raise", "Rear Delt Fly")
    add("Shoulders", "Cable", "Face Pull")
    add("Arms", "Barbell", "Barbell Curl", "Close-Grip Bench Press", "Skull Crusher")
    add("Arms", "Dumbbell", "Bicep Curl", "Hammer Curl")
    add("Arms", "Cable", "Triceps Pushdown", "Cable Curl")
    add("Core", "Bodyweight", "Hanging Leg Raise", "Sit-up", kind = Kind.BODYWEIGHT)
    add("Core", "Bodyweight", "Plank", "Side Plank", kind = Kind.TIMED)
    add("Core", "Cable", "Cable Crunch")
    return list
}
