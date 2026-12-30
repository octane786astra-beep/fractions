package com.fractions.fakechat

import androidx.annotation.StringRes

/** A made-up person who can send messages. */
data class FakePerson(
  val key: String,
  @param:StringRes val nameRes: Int,
  val color: Int,
)

/** A chat with one person, or a group. [id] is also the notification tag and the shortcut id. */
data class FakeChat(
  val id: String,
  @param:StringRes val titleRes: Int,
  val color: Int,
  val members: List<FakePerson>,
  val isGroup: Boolean,
)

/** One message. [senderKey] is null for the user's own messages. */
data class FakeMessage(
  val senderKey: String?,
  val text: String,
  val time: Long,
)

data class FakeReply(
  val chatId: String,
  val text: String,
  val time: Long,
)

object Chats {
  val people: List<FakePerson> = listOf(
    FakePerson("mia", R.string.person_mia, 0xFFB4513C.toInt()),
    FakePerson("leo", R.string.person_leo, 0xFF3A6EA5.toInt()),
    FakePerson("priya", R.string.person_priya, 0xFF7A4E9C.toInt()),
    FakePerson("tom", R.string.person_tom, 0xFF3F7D4E.toInt()),
  )

  val direct: List<FakeChat> = people.map { person ->
    FakeChat(
      id = "chat_" + person.key,
      titleRes = person.nameRes,
      color = person.color,
      members = listOf(person),
      isGroup = false,
    )
  }

  val group: FakeChat = FakeChat(
    id = "chat_weekend_hike",
    titleRes = R.string.group_hike,
    color = 0xFF8A6D1F.toInt(),
    members = people,
    isGroup = true,
  )

  val all: List<FakeChat> = direct + group

  fun chat(id: String?): FakeChat? = all.firstOrNull { it.id == id }

  fun person(key: String?): FakePerson? = people.firstOrNull { it.key == key }
}
