package com.scamchickenwings.todoapp.domain.model

/** B14: a topic that groups todos, such as "Phu Quoc trip". [icon] is a key of the shared icon set. */
data class Category(
    val id: Long,
    val name: String,
    val icon: String,
    /** B15: todos in it that are done, of all in it. */
    val done: Int = 0,
    val total: Int = 0,
) {
    companion object {
        const val MAX_NAME_LENGTH = 50
    }
}

enum class CategoryError { NAME_EMPTY, NAME_TOO_LONG, NAME_TAKEN, NOT_FOUND }

/** Thrown by CategoryRepository when a rule is broken; nothing has been saved. */
class CategoryRuleException(val error: CategoryError) : Exception("Category rule broken: $error")
