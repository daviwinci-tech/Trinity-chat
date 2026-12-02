import { serve } from "https://deno.land/std@0.168.0/http/server.ts"
import { createClient } from "https://esm.sh/@supabase/supabase-js@2"

const corsHeaders = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Headers': 'authorization, x-client-info, apikey, content-type',
}

serve(async (req) => {
  if (req.method === 'OPTIONS') {
    return new Response('ok', { headers: corsHeaders })
  }

  try {
    const authHeader = req.headers.get('Authorization')
    if (!authHeader) {
      return new Response(JSON.stringify({ error: 'Missing Authorization header' }), {
        status: 401,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const supabaseUrl = Deno.env.get('SUPABASE_URL') ?? ''
    const supabaseAnonKey = Deno.env.get('SUPABASE_ANON_KEY') ?? ''
    const supabaseServiceKey = Deno.env.get('SUPABASE_SERVICE_ROLE_KEY') ?? ''
    const geminiApiKey = Deno.env.get('GEMINI_API_KEY') ?? ''

    if (!geminiApiKey) {
      return new Response(JSON.stringify({ error: 'GEMINI_API_KEY is not configured on server' }), {
        status: 500,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const supabaseUser = createClient(supabaseUrl, supabaseAnonKey, {
      global: { headers: { Authorization: authHeader } },
    })
    const supabaseAdmin = supabaseServiceKey
      ? createClient(supabaseUrl, supabaseServiceKey)
      : supabaseUser

    const { data: { user }, error: userError } = await supabaseUser.auth.getUser()
    if (userError || !user) {
      return new Response(JSON.stringify({ error: 'Unauthorized user' }), {
        status: 401,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const body = await req.json()
    const conversationId: string | undefined = body.conversationId
    const message: string | undefined = body.message
    const action: string | undefined = body.action

    if (!conversationId || !message) {
      return new Response(JSON.stringify({ error: 'Missing conversationId or message' }), {
        status: 400,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const { data: membership, error: memberError } = await supabaseUser
      .from('conversation_members')
      .select('role')
      .eq('conversation_id', conversationId)
      .eq('user_id', user.id)
      .single()

    if (memberError || !membership) {
      return new Response(JSON.stringify({ error: 'Forbidden: Not a member of this conversation' }), {
        status: 403,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const { data: settingsRow } = await supabaseUser
      .from('ai_settings')
      .select('*')
      .eq('conversation_id', conversationId)
      .maybeSingle()

    const enabled = settingsRow?.enabled ?? true
    if (!action && !enabled) {
      return new Response(JSON.stringify({ success: false, reply: 'AI účastník je v této konverzaci vypnutý.' }), {
        status: 200,
        headers: { ...corsHeaders, 'Content-Type': 'application/json' },
      })
    }

    const personality = settingsRow?.personality ?? body.personality ?? 'Friendly'
    const language = settingsRow?.language ?? body.language ?? 'Czech'
    const temperature = Number(settingsRow?.creativity ?? body.creativity ?? 0.7)
    const autoContext = settingsRow?.auto_context ?? true

    let contextBlock = ''
    if (autoContext && !action) {
      const { data: recentMessages } = await supabaseUser
        .from('messages')
        .select('sender_type, content')
        .eq('conversation_id', conversationId)
        .order('created_at', { ascending: false })
        .limit(10)

      if (recentMessages && recentMessages.length > 0) {
        contextBlock = recentMessages
          .reverse()
          .map((m) => `[${m.sender_type}]: ${m.content}`)
          .join('\n')
      }
    }

    const systemInstruction = `Jsi Gemini AI v aplikaci Trinity Chat. Osobnost: ${personality}. Jazyk odpovědi: ${language}. Odpovídej věcně, přehledně a přirozeně.`
    const promptText = action
      ? `Proveď akci "${action}" nad touto zprávou:\n"${message}"`
      : contextBlock
        ? `Historie konverzace:\n${contextBlock}\n\nAktuální dotaz uživatele:\n${message}`
        : message

    const geminiResponse = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${geminiApiKey}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: systemInstruction }] },
          contents: [{ parts: [{ text: promptText }] }],
          generationConfig: { temperature },
        }),
      }
    )

    const geminiData = await geminiResponse.json()
    const aiReplyText =
      geminiData.candidates?.[0]?.content?.parts?.[0]?.text ||
      'Omlouvám se, nepodařilo se vygenerovat odpověď.'

    // Akce na zprávu (Vysvětlit, Shrnout, Přeložit, Navrhnout odpověď) se vrací jen volajícímu
    if (!action) {
      const now = Date.now()
      const aiMessageId = 'ai_' + crypto.randomUUID().substring(0, 8)
      await supabaseAdmin.from('messages').insert({
        id: aiMessageId,
        conversation_id: conversationId,
        sender_id: 'user_gemini',
        sender_type: 'AI',
        content: aiReplyText,
        created_at: now,
        status: 'DELIVERED',
      })
      await supabaseAdmin
        .from('conversations')
        .update({
          last_message_text: `Gemini AI: ${aiReplyText.slice(0, 80)}`,
          last_message_time: now,
        })
        .eq('id', conversationId)
    }

    return new Response(JSON.stringify({ success: true, reply: aiReplyText }), {
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  } catch (error) {
    return new Response(JSON.stringify({ error: error.message }), {
      status: 500,
      headers: { ...corsHeaders, 'Content-Type': 'application/json' },
    })
  }
})
