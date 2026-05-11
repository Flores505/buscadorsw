package com.example.buscadorsw

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.observe
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

// ==================== 1. MODELO DE DATOS ====================
data class User(
    val id: Int,
    val name: String,
    val username: String,
    val email: String
)

// ==================== 2. API SERVICE ====================
interface ApiService {
    @GET("users")
    suspend fun getUsers(): List<User>
}

// ==================== 3. RESULTADOS (Loading, Success, Error) ====================
sealed class Result<out T> {
    object Loading : Result<Nothing>()
    data class Success<out T>(val data: T) : Result<T>()
    data class Error(val message: String) : Result<Nothing>()
}

// ==================== 4. REPOSITORIO ====================
class UserRepository(private val apiService: ApiService) {

    suspend fun getUsers(): Flow<Result<List<User>>> = flow {
        try {
            emit(Result.Loading)
            val users = apiService.getUsers()
            emit(Result.Success(users))
        } catch (e: Exception) {
            emit(Result.Error(e.message ?: "Error desconocido"))
        }
    }
}

// ==================== 5. VIEWMODEL ====================
class UserViewModel(private val repository: UserRepository) : ViewModel() {

    private val _users = MutableLiveData<Result<List<User>>>()
    val users: LiveData<Result<List<User>>> = _users

    fun loadUsers() {
        viewModelScope.launch {
            repository.getUsers().collect { result ->
                _users.value = result
            }
        }
    }
}

// ==================== 6. ADAPTADOR DEL RECYCLERVIEW ====================
class UserAdapter(private var users: List<User>) :
    RecyclerView.Adapter<UserAdapter.UserViewHolder>() {

    fun updateUsers(newUsers: List<User>) {
        users = newUsers
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_user, parent, false)
        return UserViewHolder(view)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        holder.bind(users[position])
    }

    override fun getItemCount() = users.size

    class UserViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivAvatar: ImageView = itemView.findViewById(R.id.ivAvatar)
        private val tvName: TextView = itemView.findViewById(R.id.tvName)
        private val tvUsername: TextView = itemView.findViewById(R.id.tvUsername)
        private val tvEmail: TextView = itemView.findViewById(R.id.tvEmail)

        fun bind(user: User) {
            tvName.text = user.name
            tvUsername.text = "@${user.username}"
            tvEmail.text = user.email

            // Coil: Cargar imagen genérica de internet
            val imageUrl = "https://picsum.photos/200/200?random=${user.id}"
            ivAvatar.load(imageUrl) {
                placeholder(android.R.drawable.ic_menu_gallery)
                error(android.R.drawable.ic_menu_close_clear_cancel)
                crossfade(true)
            }
        }
    }
}

// ==================== 7. ACTIVITY PRINCIPAL ====================
class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvError: TextView
    private lateinit var adapter: UserAdapter
    private lateinit var viewModel: UserViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Inicializar views
        recyclerView = findViewById(R.id.recyclerView)
        progressBar = findViewById(R.id.progressBar)
        tvError = findViewById(R.id.tvError)

        setupRecyclerView()
        setupViewModel()
        observeUsers()

        // Cargar datos
        viewModel.loadUsers()
    }

    private fun setupRecyclerView() {
        adapter = UserAdapter(emptyList())
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    private fun setupViewModel() {
        // Configurar Retrofit
        val retrofit = Retrofit.Builder()
            .baseUrl("https://jsonplaceholder.typicode.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val apiService = retrofit.create(ApiService::class.java)
        val repository = UserRepository(apiService)

        viewModel = UserViewModel(repository)
    }

    private fun observeUsers() {
        viewModel.users.observe(this) { result ->
            when (result) {
                is Result.Loading -> {
                    progressBar.visibility = View.VISIBLE
                    recyclerView.visibility = View.GONE
                    tvError.visibility = View.GONE
                }
                is Result.Success -> {
                    progressBar.visibility = View.GONE
                    recyclerView.visibility = View.VISIBLE
                    tvError.visibility = View.GONE
                    adapter.updateUsers(result.data)
                }
                is Result.Error -> {
                    progressBar.visibility = View.GONE
                    recyclerView.visibility = View.GONE
                    tvError.visibility = View.VISIBLE
                    tvError.text = "Error: ${result.message}"
                }
            }
        }
    }
}