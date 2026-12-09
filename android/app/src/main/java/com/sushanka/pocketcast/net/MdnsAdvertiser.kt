package com.sushanka.pocketcast.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo

/** Advertises _pocketcast._tcp over mDNS so the laptop can auto-discover the phone. */
class MdnsAdvertiser(context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var listener: NsdManager.RegistrationListener? = null

    fun advertise(ctrlPort: Int) {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = "PocketCast Studio"
            serviceType = "_pocketcast._tcp"
            port = ctrlPort
            setAttribute("v", PROTOCOL_VERSION.toString())
            setAttribute("ctrl", ctrlPort.toString())
        }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo?) {}
            override fun onRegistrationFailed(info: NsdServiceInfo?, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo?) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo?, errorCode: Int) {}
        }
        listener = l
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, l)
    }

    fun unregister() {
        listener?.let { runCatching { nsd.unregisterService(it) } }
        listener = null
    }
}
