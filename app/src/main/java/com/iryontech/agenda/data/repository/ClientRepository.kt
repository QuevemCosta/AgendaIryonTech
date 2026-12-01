package com.iryontech.agenda.data.repository

import com.iryontech.agenda.data.local.dao.ClientDao
import com.iryontech.agenda.data.local.toDomain
import com.iryontech.agenda.data.local.toEntity
import com.iryontech.agenda.domain.model.Client
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ClientRepository @Inject constructor(
    private val clientDao: ClientDao
) {
    fun observeAll(): Flow<List<Client>> =
        clientDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeActive(): Flow<List<Client>> =
        clientDao.observeActive().map { list -> list.map { it.toDomain() } }

    suspend fun getById(id: Long): Client? = clientDao.getById(id)?.toDomain()

    suspend fun findPotentialDuplicates(name: String, phone: String, excludeId: Long = 0): List<Client> =
        clientDao.findPotentialDuplicates(name.trim(), phone.trim(), excludeId).map { it.toDomain() }

    suspend fun save(client: Client): Long {
        val now = System.currentTimeMillis()
        return if (client.id == 0L) {
            clientDao.insert(client.copy(createdAt = now, updatedAt = now).toEntity())
        } else {
            clientDao.update(client.copy(updatedAt = now).toEntity())
            client.id
        }
    }

    suspend fun setArchived(id: Long, archived: Boolean) {
        clientDao.setArchived(id, archived, System.currentTimeMillis())
    }
}
