package com.dnsswitch.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dnsswitch.app.data.*
import com.dnsswitch.app.vpn.DnsVpnService
import kotlinx.coroutines.launch

class MainActivity:ComponentActivity() {
    private lateinit var store:ProfileStore
    private var pending="cloudflare"
    private var startAfterConsent=false
    private val consent=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if(it.resultCode==Activity.RESULT_OK && startAfterConsent) launchVpn(pending)
    }
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        store=ProfileStore(this)
        setContent {
            MaterialTheme(colorScheme=darkColorScheme()) {
                var profiles by remember { mutableStateOf(store.all()) }
                var selected by remember { mutableStateOf(store.selected()) }
                var connected by remember { mutableStateOf(false) }
                var name by remember { mutableStateOf("") }
                var endpoint by remember { mutableStateOf("") }
                var bootstrap by remember { mutableStateOf("") }
                var protocol by remember { mutableStateOf(DnsProtocol.DOH) }
                val scope=rememberCoroutineScope()
                // Re-open behaviour: request VPN consent if needed, then reconnect to last profile.
                LaunchedEffect(Unit) {
                    if(intent.getBooleanExtra("manual_disconnect",false).not()) {
                        pending=selected
                        val prep=VpnService.prepare(this@MainActivity)
                        if(prep==null) launchVpn(selected) else { startAfterConsent=true; consent.launch(prep) }
                    }
                }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text("DNS Switch",style=MaterialTheme.typography.headlineMedium)
                        Text(if(connected) "DNS-only VPN requested" else "Disconnected",color=MaterialTheme.colorScheme.primary)
                        Button(onClick={
                            if(connected) {
                                startService(Intent(this@MainActivity,DnsVpnService::class.java).setAction(DnsVpnService.STOP))
                                connected=false
                            } else {
                                pending=selected;val prep=VpnService.prepare(this@MainActivity)
                                if(prep==null) { launchVpn(selected);connected=true } else { startAfterConsent=true;consent.launch(prep) }
                            }
                        },modifier=Modifier.fillMaxWidth()) { Text(if(connected)"Disconnect" else "Connect") }
                        Text("DNS profiles",style=MaterialTheme.typography.titleLarge)
                        LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                            items(profiles) { p ->
                                Card(onClick={
                                    selected=p.id;store.save(profiles,selected)
                                    if(connected) launchVpn(selected)
                                }) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text(p.name,style=MaterialTheme.typography.titleMedium)
                                            Text(p.servers.joinToString("  •  "){it.protocol.name},style=MaterialTheme.typography.bodySmall)
                                        }
                                        RadioButton(selected==p.id,{selected=p.id;store.save(profiles,selected);if(connected)launchVpn(selected)})
                                    }
                                }
                            }
                        }
                        Text("Add custom DNS profile",style=MaterialTheme.typography.titleLarge)
                        OutlinedTextField(name,{name=it},label={Text("Profile name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(endpoint,{endpoint=it},label={Text("DNS IP or endpoint")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(bootstrap,{bootstrap=it},label={Text("Bootstrap IP (for DoH/DoT)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded,{expanded=it}) {
                            OutlinedTextField(protocol.name,{},readOnly=true,label={Text("Protocol")},modifier=Modifier.menuAnchor().fillMaxWidth())
                            ExposedDropdownMenu(expanded,{expanded=false}) {
                                DnsProtocol.entries.forEach { item -> DropdownMenuItem(text={Text(item.name)},onClick={protocol=item;expanded=false}) }
                            }
                        }
                        Button(onClick={
                            val port=when(protocol){DnsProtocol.UDP,DnsProtocol.TCP->53;DnsProtocol.DOH->443;DnsProtocol.DOT->853}
                            val valid=when(protocol){DnsProtocol.DOH->endpoint.startsWith("https://");DnsProtocol.DOT->endpoint.isNotBlank();else->endpoint.isNotBlank()}
                            if(name.isNotBlank() && valid) {
                                profiles=store.add(name,protocol,endpoint,port,bootstrap)
                                selected=profiles.last().id;store.save(profiles,selected)
                                name="";endpoint="";bootstrap=""
                                if(connected) launchVpn(selected)
                            }
                        },modifier=Modifier.fillMaxWidth(),enabled=name.isNotBlank()&&endpoint.isNotBlank()) { Text("Save profile") }
                    }
                }
            }
        }
    }
    private fun launchVpn(id:String) {
        val i=Intent(this,DnsVpnService::class.java).setAction(DnsVpnService.START).putExtra(DnsVpnService.PROFILE,id)
        ContextCompat.startForegroundService(this,i)
    }
}
