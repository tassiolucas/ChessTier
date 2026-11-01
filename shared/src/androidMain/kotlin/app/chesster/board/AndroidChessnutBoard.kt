package app.chesster.board

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.UUID

class AndroidChessnutBoard(
    private val context: Context,
) : ChessnutBoard {
    private val main = Handler(Looper.getMainLooper())
    private val scope = kotlinx.coroutines.CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val connectMutex = Mutex()

    private val _connected = MutableStateFlow(false)
    private val _lastPlacement = MutableStateFlow<String?>(null)
    private val _link = MutableStateFlow(BoardLink(message = "Toque em conectar"))
    private val _battery = MutableStateFlow<BatteryInfo?>(null)

    override val connectsOnInitialize = false
    override val connected: StateFlow<Boolean> = _connected
    override val lastPlacement: StateFlow<String?> = _lastPlacement
    override val link: StateFlow<BoardLink> = _link
    override val battery: StateFlow<BatteryInfo?> = _battery

    private var listener: (suspend (String) -> Unit)? = null
    private var session: GattSession? = null

    override suspend fun connect() = connectMutex.withLock {
        if (_connected.value) return
        if (!hasRadioPermission()) {
            markUnavailable("Permissão de Bluetooth necessária para achar o Chessnut.")
            return
        }
        val adapter = bluetoothAdapter()
        if (adapter == null || !adapter.isEnabled) {
            markUnavailable("Bluetooth desligado.")
            return
        }
        _link.value = BoardLink(BoardPhase.Searching, "Procurando Chessnut…")
        val device = try {
            withTimeout(12_000) { scan(adapter) }
        } catch (_: TimeoutCancellationException) {
            markUnavailable("Nenhum Chessnut encontrado. Feche o app oficial e tente de novo.")
            return
        } catch (error: Exception) {
            markUnavailable(error.message ?: "Falha na varredura.")
            return
        }
        val name = device.name ?: "Chessnut"
        _link.value = BoardLink(BoardPhase.Searching, "Conectando a $name…", name)
        try {
            withTimeout(20_000) { open(device, name) }
        } catch (_: TimeoutCancellationException) {
            disconnectQuiet()
            markUnavailable("O Chessnut não respondeu a tempo.")
        } catch (error: Exception) {
            disconnectQuiet()
            markUnavailable(error.message ?: "Falha ao conectar.")
        }
    }

    override suspend fun disconnect() {
        disconnectQuiet()
        _connected.value = false
        _link.value = BoardLink(message = "Desconectado")
    }

    override suspend fun startPositionStream() {
        session?.enqueue(CMD_ENABLE_FEN)
    }

    override suspend fun setLeds(squares: Set<String>) {
        session?.enqueue(encodeLedCommand(squares))
    }

    override suspend fun clearLeds() {
        setLeds(emptySet())
    }

    override suspend fun readBattery(): BatteryInfo? {
        session?.enqueue(CMD_READ_BATTERY)
        return _battery.value
    }

    override fun setPlacementListener(listener: suspend (String) -> Unit) {
        this.listener = listener
    }

    override fun markUnavailable(message: String) {
        _link.value = BoardLink(BoardPhase.Error, message, _link.value.deviceName)
    }

    @SuppressLint("MissingPermission")
    private suspend fun scan(adapter: BluetoothAdapter): BluetoothDevice {
        val scanner = adapter.bluetoothLeScanner
            ?: throw IllegalStateException("Scanner BLE indisponível.")
        val found = CompletableDeferred<BluetoothDevice>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val name = result.scanRecord?.deviceName ?: result.device.name
                if (name != null && name.startsWith(NAME_PREFIX) && found.complete(result.device)) {
                    scanner.stopScan(this)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                found.completeExceptionally(IllegalStateException("Varredura falhou ($errorCode)."))
            }
        }
        found.invokeOnCompletion {
            main.post {
                runCatching { scanner.stopScan(callback) }
            }
        }
        main.post {
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                callback,
            )
        }
        return found.await()
    }

    @SuppressLint("MissingPermission")
    private suspend fun open(device: BluetoothDevice, name: String) {
        val ready = CompletableDeferred<Unit>()
        val gattSession = GattSession(name, ready)
        session = gattSession
        main.post {
            val gatt = device.connectGatt(context, false, gattSession, BluetoothDevice.TRANSPORT_LE)
            gattSession.attach(gatt)
        }
        ready.await()
    }

    @SuppressLint("MissingPermission")
    private fun disconnectQuiet() {
        val current = session
        session = null
        current?.close()
    }

    private fun bluetoothAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    private fun hasRadioPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_SCAN) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    private fun publishPlacement(placement: String) {
        _lastPlacement.value = placement
        val callback = listener ?: return
        scope.launch { callback(placement) }
    }

    private fun publishBattery(info: BatteryInfo) {
        _battery.value = info
    }

    private fun onLinkReady(name: String) {
        _connected.value = true
        _link.value = BoardLink(BoardPhase.Connected, "Conectado", name)
    }

    private fun onLinkLost() {
        _connected.value = false
        if (_link.value.phase == BoardPhase.Connected) {
            _link.value = BoardLink(message = "Chessnut desconectado")
        }
    }

    private inner class GattSession(
        private val name: String,
        private val ready: CompletableDeferred<Unit>,
    ) : BluetoothGattCallback() {
        private var gatt: BluetoothGatt? = null
        private var fenChar: BluetoothGattCharacteristic? = null
        private var cmdWrite: BluetoothGattCharacteristic? = null
        private var cmdNotify: BluetoothGattCharacteristic? = null
        private var afterDescriptor: (() -> Unit)? = null
        private val writes = ArrayDeque<ByteArray>()
        private var writeBusy = false
        private val fenAssembler = FenPacketAssembler()

        fun attach(gatt: BluetoothGatt) {
            this.gatt = gatt
        }

        fun enqueue(bytes: ByteArray) {
            main.post {
                writes.addLast(bytes.copyOf())
                drain()
            }
        }

        @SuppressLint("MissingPermission")
        fun close() {
            main.post {
                gatt?.disconnect()
                gatt?.close()
                gatt = null
            }
        }

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail("Conexão recusada ($status).")
                    return
                }
                if (!gatt.requestMtu(MTU)) {
                    gatt.discoverServices()
                }
                return
            }
            if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                onLinkLost()
                if (!ready.isCompleted) {
                    ready.completeExceptionally(IllegalStateException("Conexão encerrada ($status)."))
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            gatt.discoverServices()
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("Não foi possível ler os serviços ($status).")
                return
            }
            val fenService = gatt.getService(UUID.fromString(ChessnutUuids.FEN_SERVICE))
            val cmdService = gatt.getService(UUID.fromString(ChessnutUuids.CMD_SERVICE))
            fenChar = fenService?.getCharacteristic(UUID.fromString(ChessnutUuids.FEN_CHAR))
            cmdWrite = cmdService?.getCharacteristic(UUID.fromString(ChessnutUuids.CMD_WRITE))
            cmdNotify = cmdService?.getCharacteristic(UUID.fromString(ChessnutUuids.CMD_NOTIFY))
            if (fenChar == null || cmdWrite == null || cmdNotify == null) {
                fail("Serviço Chessnut não encontrado.")
                return
            }
            enableNotify(fenChar!!) {
                enableNotify(cmdNotify!!) {
                    enqueue(CMD_ENABLE_FEN)
                    enqueue(CMD_READ_BATTERY)
                    onLinkReady(name)
                    if (!ready.isCompleted) ready.complete(Unit)
                }
            }
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            val value = characteristic.value ?: return
            handleNotify(characteristic.uuid, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleNotify(characteristic.uuid, value)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            val next = afterDescriptor
            afterDescriptor = null
            if (status != BluetoothGatt.GATT_SUCCESS) {
                fail("O tabuleiro recusou as notificações.")
                return
            }
            next?.invoke()
        }

        @SuppressLint("MissingPermission")
        private fun enableNotify(characteristic: BluetoothGattCharacteristic, next: () -> Unit) {
            val current = gatt ?: return
            current.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CCCD)
            if (descriptor == null) {
                fail("Característica sem notificações.")
                return
            }
            afterDescriptor = next
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                current.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                current.writeDescriptor(descriptor)
            }
        }

        @SuppressLint("MissingPermission")
        private fun drain() {
            if (writeBusy) return
            val next = writes.removeFirstOrNull() ?: return
            val current = gatt
            val characteristic = cmdWrite
            if (current == null || characteristic == null) return
            writeBusy = true
            val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                current.writeCharacteristic(
                    characteristic,
                    next,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE,
                ) == BluetoothGatt.GATT_SUCCESS
            } else {
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                characteristic.value = next
                @Suppress("DEPRECATION")
                current.writeCharacteristic(characteristic)
            }
            main.postDelayed({
                writeBusy = false
                if (started) drain()
            }, 80)
        }

        private fun handleNotify(uuid: UUID, value: ByteArray) {
            when (uuid) {
                UUID.fromString(ChessnutUuids.FEN_CHAR) -> {
                    for (packet in fenAssembler.push(value)) {
                        val placement = runCatching { decodePositionBytes(packet) }.getOrNull() ?: continue
                        publishPlacement(placement)
                    }
                }
                UUID.fromString(ChessnutUuids.CMD_NOTIFY) -> {
                    if (value.size < 3 || value[0] != BATTERY_HEADER || value[1] != BATTERY_LEN) return
                    val level = value[2].toInt() and 0xFF
                    publishBattery(
                        BatteryInfo(
                            percent = level and 0x7F,
                            charging = level and 0x80 != 0,
                        ),
                    )
                }
            }
        }

        private fun fail(message: String) {
            markUnavailable(message)
            if (!ready.isCompleted) ready.completeExceptionally(IllegalStateException(message))
        }
    }

    private companion object {
        const val NAME_PREFIX = "Chessnut"
        const val MTU = 500
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        const val BATTERY_HEADER: Byte = 0x2A
        const val BATTERY_LEN: Byte = 0x02
    }
}
