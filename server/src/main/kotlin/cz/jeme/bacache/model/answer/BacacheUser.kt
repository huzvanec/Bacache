package cz.jeme.bacache.model.answer

import io.ktor.http.Url
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.uuid.Uuid

@Serializable
data class BacacheUser(
    override val name: String,
    override val uuid: Uuid,
    override val abbreviation: String?,
    @SerialName("profile_picture_url")
    val profilePictureUrl: Url?,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val email: String?
) : NamedBacacheEntity