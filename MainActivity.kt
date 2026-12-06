package com.example.twochat

import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.security.MessageDigest

data class ChatMessage(
    val text: String = "",
    val sender: String = "",
    val sentAt: Long = 0L
)

class MainActivity : AppCompatActivity() {
    private val bg = Color.rgb(13, 12, 22)
    private val purple = Color.rgb(133, 92, 255)
    private lateinit var root: LinearLayout
    private lateinit var messagesBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private var roomRef: DatabaseReference? = null
    private var listener: ChildEventListener? = null
    private var nickname = "أنا"
    private var roomId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            FirebaseApp.initializeApp(this)
        } catch (_: Exception) { }
        showGate()
    }

    private fun setupRoot() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
            setBackgroundColor(bg)
        }
        setContentView(root)
    }

    private fun title(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 25f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(8, 18, 8, 22)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun showGate() {
        setupRoot()
        root.addView(title("TwoChat"))
        val intro = TextView(this).apply {
            text = "محادثة خاصة بين جوج أشخاص"
            textSize = 16f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
        }
        root.addView(intro)
        val name = EditText(this).apply {
            hint = "الاسم اللي غادي يبان"; setSingleLine(); setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY); setPadding(14, 12, 14, 12)
        }
        root.addView(name, matchWrap())
        val code = EditText(this).apply {
            hint = "الكود السري المشترك"; setSingleLine()
            setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setPadding(14, 12, 14, 12)
        }
        root.addView(code, matchWrap())
        val join = Button(this).apply {
            text = "دخول للمحادثة"
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(purple))
            setTextColor(Color.WHITE)
            setOnClickListener {
                nickname = name.text.toString().trim().ifBlank { "صاحبي" }
                val secret = code.text.toString().trim()
                if (secret.length < 10) {
                    Toast.makeText(this@MainActivity, "استعملو كود طويل من 10 حروف أو أكثر", Toast.LENGTH_LONG).show()
                } else {
                    joinRoom(secret)
                }
            }
        }
        root.addView(join, matchWrap())
        val note = TextView(this).apply {
            text = "استعملو نفس الكود بجوج. اختارو كود قوي وما تشاركوه مع حتى واحد."
            textSize = 13f; setTextColor(Color.LTGRAY); setPadding(4, 18, 4, 4)
        }
        root.addView(note)
    }

    private fun joinRoom(secret: String) {
        val auth = FirebaseAuth.getInstance()
        auth.signInAnonymously().addOnSuccessListener {
            roomId = sha256(secret)
            roomRef = FirebaseDatabase.getInstance().reference
                .child("rooms").child(roomId).child("messages")
            showChat()
            listenMessages()
        }.addOnFailureListener {
            Toast.makeText(this, "تعذر الاتصال. تأكد من إعداد Firebase والإنترنت.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showChat() {
        setupRoot()
        root.addView(title("TwoChat  •  محادثتنا"))
        val scroll = ScrollView(this)
        messagesBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(messagesBox)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "كتب رسالة..."; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setSingleLine(); setPadding(12, 8, 12, 8)
        }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        sendButton = Button(this).apply {
            text = "إرسال"; setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(purple))
            setOnClickListener { sendMessage() }
        }
        row.addView(sendButton)
        root.addView(row)
    }

    private fun listenMessages() {
        val ref = roomRef ?: return
        listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val msg = snapshot.getValue(ChatMessage::class.java) ?: return
                addBubble(msg)
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@MainActivity, "تعذر تحميل الرسائل", Toast.LENGTH_SHORT).show()
            }
        }
        ref.limitToLast(100).addChildEventListener(listener!!)
    }

    private fun addBubble(msg: ChatMessage) {
        runOnUiThread {
            val bubble = TextView(this).apply {
                text = "${msg.sender}:  ${msg.text}"
                textSize = 16f
                setTextColor(Color.WHITE)
                setPadding(14, 10, 14, 10)
                setBackgroundColor(if (msg.sender == nickname) Color.rgb(74, 48, 130) else Color.rgb(42, 40, 52))
            }
            val params = LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, 6, 0, 6)
            }
            messagesBox.addView(bubble, params)
        }
    }

    private fun sendMessage() {
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        sendButton.isEnabled = false
        val msg = ChatMessage(text, nickname, System.currentTimeMillis())
        roomRef?.push()?.setValue(msg)?.addOnCompleteListener {
            sendButton.isEnabled = true
            if (it.isSuccessful) input.setText("")
            else Toast.makeText(this, "ما قدرناش نرسلو الرسالة", Toast.LENGTH_SHORT).show()
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 10, 0, 10) }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    override fun onDestroy() {
        if (listener != null) roomRef?.removeEventListener(listener!!)
        super.onDestroy()
    }
}
