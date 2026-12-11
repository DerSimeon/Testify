package lol.simeon.testify.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import lol.simeon.testify.core.model.MinecraftVersion
import lol.simeon.testify.protocol.registry.ConfigurationPackets
import lol.simeon.testify.protocol.registry.LoginPackets
import lol.simeon.testify.protocol.registry.PlayPackets
import lol.simeon.testify.protocol.registry.StatusPackets

/**
 * Checks every registry packet id against `packets.json` produced by each server jar's data generator
 * (`java -DbundlerMainClass=net.minecraft.data.Main -jar paper.jar --reports`), stored under `packets/<version>.json`.
 */
class PacketIdSnapshotTest {
    @Test
    fun `registry packet ids match server data generator reports`() {
        MinecraftVersion.entries.forEach { version ->
            val report = loadReport(version)
            val actual = registryIds(version, PlayPackets.forVersion(version))
            val expected = actual.mapValues { (key, _) -> report.getValue(key) }
            assertEquals(expected, actual, "Packet ids for ${version.id}")
        }
    }

    private fun loadReport(version: MinecraftVersion): Map<String, Int> {
        val text = checkNotNull(javaClass.getResource("/packets/${version.id}.json")) {
            "Missing packets/${version.id}.json snapshot"
        }.readText()
        return Json.parseToJsonElement(text).jsonObject.flatMap { (state, directions) ->
            directions.jsonObject.flatMap { (direction, packets) ->
                packets.jsonObject.map { (name, packet) ->
                    "$state/$direction/${name.removePrefix("minecraft:")}" to
                        packet.jsonObject.getValue("protocol_id").jsonPrimitive.int
                }
            }
        }.toMap()
    }

    private fun registryIds(version: MinecraftVersion, play: PlayPackets): Map<String, Int> =
        mapOf(
            "handshake/serverbound/intention" to StatusPackets.HANDSHAKE_SERVERBOUND,
            "status/serverbound/status_request" to StatusPackets.STATUS_REQUEST_SERVERBOUND,
            "status/serverbound/ping_request" to StatusPackets.PING_REQUEST_SERVERBOUND,
            "status/clientbound/status_response" to StatusPackets.STATUS_RESPONSE_CLIENTBOUND,
            "status/clientbound/pong_response" to StatusPackets.PONG_RESPONSE_CLIENTBOUND,
            "login/serverbound/hello" to LoginPackets.LOGIN_START_SERVERBOUND,
            "login/serverbound/custom_query_answer" to LoginPackets.LOGIN_PLUGIN_RESPONSE_SERVERBOUND,
            "login/serverbound/login_acknowledged" to LoginPackets.LOGIN_ACKNOWLEDGED_SERVERBOUND,
            "login/clientbound/login_disconnect" to LoginPackets.DISCONNECT_CLIENTBOUND,
            "login/clientbound/hello" to LoginPackets.ENCRYPTION_REQUEST_CLIENTBOUND,
            "login/clientbound/login_finished" to LoginPackets.LOGIN_SUCCESS_CLIENTBOUND,
            "login/clientbound/login_compression" to LoginPackets.SET_COMPRESSION_CLIENTBOUND,
            "login/clientbound/custom_query" to LoginPackets.LOGIN_PLUGIN_REQUEST_CLIENTBOUND,
            "configuration/serverbound/client_information" to ConfigurationPackets.CLIENT_INFORMATION_SERVERBOUND,
            "configuration/serverbound/custom_payload" to ConfigurationPackets.CUSTOM_PAYLOAD_SERVERBOUND,
            "configuration/serverbound/finish_configuration" to ConfigurationPackets.FINISH_CONFIGURATION_SERVERBOUND,
            "configuration/serverbound/keep_alive" to ConfigurationPackets.KEEP_ALIVE_SERVERBOUND,
            "configuration/serverbound/pong" to ConfigurationPackets.PONG_SERVERBOUND,
            "configuration/serverbound/resource_pack" to ConfigurationPackets.RESOURCE_PACK_SERVERBOUND,
            "configuration/serverbound/select_known_packs" to ConfigurationPackets.SELECT_KNOWN_PACKS_SERVERBOUND,
            "configuration/clientbound/custom_payload" to ConfigurationPackets.CUSTOM_PAYLOAD_CLIENTBOUND,
            "configuration/clientbound/disconnect" to ConfigurationPackets.DISCONNECT_CLIENTBOUND,
            "configuration/clientbound/finish_configuration" to ConfigurationPackets.FINISH_CONFIGURATION_CLIENTBOUND,
            "configuration/clientbound/keep_alive" to ConfigurationPackets.KEEP_ALIVE_CLIENTBOUND,
            "configuration/clientbound/ping" to ConfigurationPackets.PING_CLIENTBOUND,
            "configuration/clientbound/select_known_packs" to ConfigurationPackets.selectKnownPacksClientbound(version),
            "play/serverbound/accept_teleportation" to play.acceptTeleportationServerbound,
            "play/serverbound/chat" to play.chatMessageServerbound,
            "play/serverbound/chat_command" to play.chatCommandServerbound,
            "play/serverbound/command_suggestion" to play.commandSuggestionServerbound,
            "play/serverbound/client_tick_end" to play.clientTickEndServerbound,
            "play/serverbound/container_click" to play.containerClickServerbound,
            "play/serverbound/interact" to play.interactServerbound,
            "play/serverbound/player_command" to play.playerCommandServerbound,
            "play/serverbound/player_input" to play.playerInputServerbound,
            "play/serverbound/player_action" to play.playerActionServerbound,
            "play/serverbound/move_player_pos" to play.playerPositionServerbound,
            "play/serverbound/move_player_rot" to play.playerRotationServerbound,
            "play/serverbound/move_player_pos_rot" to play.playerPositionRotationServerbound,
            "play/serverbound/player_loaded" to play.playerLoadedServerbound,
            "play/serverbound/set_carried_item" to play.setHeldItemServerbound,
            "play/serverbound/${if (version >= MinecraftVersion.V26_3) "punch" else "swing"}" to play.swingServerbound,
            "play/serverbound/use_item_on" to play.useItemOnServerbound,
            "play/serverbound/use_item" to play.useItemServerbound,
            "play/serverbound/keep_alive" to play.keepAliveServerbound,
            "play/serverbound/pong" to play.pongServerbound,
            "play/clientbound/command_suggestions" to play.commandSuggestionsClientbound,
            "play/clientbound/container_set_content" to play.containerSetContentClientbound,
            "play/clientbound/container_set_slot" to play.containerSetSlotClientbound,
            "play/clientbound/disconnect" to play.disconnectClientbound,
            "play/clientbound/disguised_chat" to play.disguisedChatClientbound,
            "play/clientbound/keep_alive" to play.keepAliveClientbound,
            "play/clientbound/level_chunk_with_light" to play.levelChunkClientbound,
            "play/clientbound/login" to play.loginClientbound,
            "play/clientbound/open_screen" to play.openScreenClientbound,
            "play/clientbound/ping" to play.pingClientbound,
            "play/clientbound/player_chat" to play.playerChatClientbound,
            "play/clientbound/player_info_update" to play.playerInfoUpdateClientbound,
            "play/clientbound/player_position" to play.playerPositionClientbound,
            "play/clientbound/respawn" to play.respawnClientbound,
            "play/clientbound/system_chat" to play.systemChatClientbound,
            "play/clientbound/set_action_bar_text" to play.actionBarClientbound,
            "play/clientbound/set_title_text" to play.titleClientbound,
            "play/clientbound/set_subtitle_text" to play.subtitleClientbound,
            "play/clientbound/set_objective" to play.setObjectiveClientbound,
            "play/clientbound/set_display_objective" to play.setDisplayObjectiveClientbound,
            "play/clientbound/set_score" to play.setScoreClientbound,
            "play/clientbound/reset_score" to play.resetScoreClientbound,
            "play/clientbound/set_player_team" to play.setPlayerTeamClientbound,
            "play/clientbound/tab_list" to play.tabListClientbound,
            "play/clientbound/player_info_remove" to play.playerInfoRemoveClientbound,
        ) + listOfNotNull(play.attackServerbound?.let { "play/serverbound/attack" to it })
}
