(() => {
  const PROTOCOL_VERSION = 1;
  const GEM_META = {
    CRIMSON: { name: "绯莓晶", short: "莓", shape: "◆" },
    AZURE: { name: "冰海晶", short: "海", shape: "●" },
    EMERALD: { name: "翠竹晶", short: "竹", shape: "▲" },
    VIOLET: { name: "星紫晶", short: "星", shape: "⬡" },
    PEARL: { name: "霜月晶", short: "月", shape: "■" },
    GOLD: { name: "蜜珀金", short: "蜜", shape: "★" }
  };
  const TIER_NAMES = {
    1: "1级·采掘熊洞",
    2: "2级·宝熊工坊",
    3: "3级·皇室熊殿"
  };
  const REGULAR_COLORS = ["CRIMSON", "AZURE", "EMERALD", "VIOLET", "PEARL"];
  const ALL_TOKENS = [...REGULAR_COLORS, "GOLD"];

  // Custom Vector SVGs for Gems, Bear-Paw Honey Gold Coin, Noble Bear Patrons, Crowns, Tiers, and AI/Human Bears!
  function tokenSvg(color, px = 14) {
    switch (color) {
      case "CRIMSON":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <polygon points="12,1.5 22,10.5 12,22.5 2,10.5" fill="#FB7185" stroke="#FFF" stroke-width="1.6"/>
          <polygon points="2,10.5 22,10.5 12,22.5" fill="#BE123C" opacity="0.85"/>
          <polygon points="12,4.5 17,10.5 12,17.5 7,10.5" fill="#FFE4E6" opacity="0.55"/>
        </svg>`;
      case "AZURE":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <path d="M12,2 C20,8.5 21.5,14.8 18.5,19.4 C15.8,22.8 8.2,22.8 5.5,19.4 C2.5,14.8 4,8.5 12,2 Z" fill="#38BDF8" stroke="#FFF" stroke-width="1.6"/>
          <polygon points="12,7 18,18 12,21.5 6,18" fill="#1D4ED8" opacity="0.8"/>
          <circle cx="9.2" cy="10" r="2.2" fill="#FFF" opacity="0.75"/>
        </svg>`;
      case "EMERALD":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <polygon points="7,2 17,2 22,7 22,17 17,22 7,22 2,17 2,7" fill="#34D399" stroke="#FFF" stroke-width="1.6"/>
          <polygon points="2,17 22,7 22,17 17,22 7,22" fill="#047857" opacity="0.85"/>
          <rect x="6.5" y="6" width="11" height="12" rx="2" fill="#D1FAE5" opacity="0.6"/>
        </svg>`;
      case "VIOLET":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <polygon points="12,1.5 21,6.5 21,17.5 12,22.5 3,17.5 3,6.5" fill="#A78BFA" stroke="#FFF" stroke-width="1.6"/>
          <polygon points="12,1.5 21,6.5 21,17.5 12,22.5 12,12" fill="#6D28D9" opacity="0.82"/>
          <polygon points="12,5.5 17.5,8.6 17.5,15.4 12,18.5 6.5,15.4 6.5,8.6" fill="#EDE9FE" opacity="0.52"/>
        </svg>`;
      case "PEARL":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <polygon points="5.5,3 18.5,3 21.5,8.5 12,21.5 2.5,8.5" fill="#E2E8F0" stroke="#FFF" stroke-width="1.6"/>
          <polygon points="2.5,8.5 21.5,8.5 12,21.5" fill="#94A3B8" opacity="0.85"/>
          <polygon points="12,4.5 13.5,8.8 17.8,10.3 13.5,11.8 12,16 10.5,11.8 6.2,10.3 10.5,8.8" fill="#FFF"/>
        </svg>`;
      case "GOLD":
        return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
          <circle cx="12" cy="12" r="10.5" fill="#FDE047" stroke="#78350F" stroke-width="1.6"/>
          <circle cx="12" cy="12" r="8.4" fill="#F59E0B"/>
          <ellipse cx="12" cy="14.6" rx="3.8" ry="2.8" fill="#78350F"/>
          <circle cx="6.8" cy="10.2" r="1.6" fill="#78350F"/>
          <circle cx="10.1" cy="7.6" r="1.7" fill="#78350F"/>
          <circle cx="13.9" cy="7.6" r="1.7" fill="#78350F"/>
          <circle cx="17.2" cy="10.2" r="1.6" fill="#78350F"/>
        </svg>`;
      default:
        return "";
    }
  }

  function crownSvg(px = 14) {
    return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
      <polygon points="3,18.5 2,7 7.8,12 12,3.5 16.2,12 22,7 21,18.5" fill="#FBBF24"/>
      <rect x="3" y="17.5" width="18" height="3.2" rx="1.2" fill="#D97706"/>
      <circle cx="12" cy="13.5" r="2.1" fill="#E11D48"/>
    </svg>`;
  }

  function bearPatronSvg(px = 16) {
    return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
      <rect x="5" y="2" width="3.2" height="6.2" rx="1.6" fill="#D99A4E"/>
      <rect x="15.8" y="2" width="3.2" height="6.2" rx="1.6" fill="#D99A4E"/>
      <polygon points="8.6,5 9.2,1.2 10.8,3.2 12,0.5 13.2,3.2 14.8,1.2 15.4,5" fill="#FBBF24"/>
      <ellipse cx="12" cy="10.5" rx="6.8" ry="5.8" fill="#D99A4E"/>
      <ellipse cx="12" cy="15.2" rx="9.2" ry="6.4" fill="#D99A4E"/>
      <ellipse cx="9.3" cy="9.4" rx="2.5" ry="3.2" fill="#FFFBEB"/>
      <ellipse cx="14.7" cy="9.4" rx="2.5" ry="3.2" fill="#FFFBEB"/>
      <circle cx="9.9" cy="10.4" r="1.1" fill="#0F172A"/><circle cx="14.1" cy="10.4" r="1.1" fill="#0F172A"/>
      <ellipse cx="12" cy="16.4" rx="7" ry="4.5" fill="#9C8279"/>
      <path d="M7.5,16.2 L16.5,16.2 C16,20.2 8,20.2 7.5,16.2 Z" fill="#4C1D24"/>
      <ellipse cx="12" cy="13.2" rx="3.2" ry="1.6" fill="#64748B"/>
    </svg>`;
  }

  function seatBearSvg(isAi, isHard = false, px = 15) {
    const color = !isAi ? "#D99A4E" : (isHard ? "#A78BFA" : "#38BDF8");
    if (isAi) {
      const eye = isHard ? "#FDE047" : "#4ADE80";
      return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
        <rect x="5" y="1.8" width="3.2" height="6.2" rx="1.6" fill="${color}"/>
        <rect x="15.8" y="1.8" width="3.2" height="6.2" rx="1.6" fill="${color}"/>
        <ellipse cx="12" cy="10.5" rx="6.8" ry="5.8" fill="${color}"/>
        <ellipse cx="12" cy="15.2" rx="9.2" ry="6.4" fill="${color}"/>
        <rect x="5.8" y="8" width="12.4" height="4.8" rx="2" fill="#0F172A"/>
        <circle cx="9.4" cy="10.4" r="1.3" fill="${eye}"/><circle cx="14.6" cy="10.4" r="1.3" fill="${eye}"/>
        <ellipse cx="12" cy="14.8" rx="3.2" ry="1.6" fill="#334155"/>
      </svg>`;
    }
    return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
      <rect x="5" y="1.8" width="3.2" height="6.2" rx="1.6" fill="${color}"/>
      <rect x="15.8" y="1.8" width="3.2" height="6.2" rx="1.6" fill="${color}"/>
      <ellipse cx="12" cy="10.5" rx="6.8" ry="5.8" fill="${color}"/>
      <ellipse cx="12" cy="15.2" rx="9.2" ry="6.4" fill="${color}"/>
      <ellipse cx="9.3" cy="9.4" rx="2.5" ry="3.2" fill="#FFFBEB"/>
      <ellipse cx="14.7" cy="9.4" rx="2.5" ry="3.2" fill="#FFFBEB"/>
      <circle cx="9.9" cy="10.4" r="1.1" fill="#0F172A"/><circle cx="14.1" cy="10.4" r="1.1" fill="#0F172A"/>
      <ellipse cx="12" cy="16.4" rx="7" ry="4.5" fill="#9C8279"/>
      <path d="M7.5,16.2 L16.5,16.2 C16,20.2 8,20.2 7.5,16.2 Z" fill="#4C1D24"/>
      <ellipse cx="12" cy="13.2" rx="3.2" ry="1.6" fill="#64748B"/>
    </svg>`;
  }

  function tierSvg(tier, px = 14) {
    const col = tier === 1 ? "#34D399" : (tier === 2 ? "#38BDF8" : "#FBBF24");
    if (tier === 1) {
      return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
        <polygon points="12,3 18,13 16,21 8,21 6,13" fill="${col}"/>
      </svg>`;
    }
    if (tier === 2) {
      return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
        <polygon points="8,5 12.5,13 11,21 5,21 3.5,13" fill="${col}" opacity="0.85"/>
        <polygon points="16,3 20.8,12.5 19,21 13,21 11.2,12.5" fill="${col}"/>
      </svg>`;
    }
    return `<svg class="svg-ico" width="${px}" height="${px}" viewBox="0 0 24 24">
      <polygon points="6,7 9.6,14 8.5,21 3.5,21 2.4,14" fill="${col}" opacity="0.82"/>
      <polygon points="18,7 21.6,14 20.5,21 15.5,21 14.4,14" fill="${col}" opacity="0.82"/>
      <polygon points="12,2 16.8,12.5 15.2,21 8.8,21 7.2,12.5" fill="${col}"/>
    </svg>`;
  }

  const state = {
    ws: null,
    roomId: null,
    joinCode: null,
    seat: null,
    maxPlayers: 4,
    isPublic: true,
    canStart: false,
    reconnectToken: null,
    snapshot: null,
    seats: [],
    rematchVotes: [],
    selectedGems: [],
    modalCardTarget: null,
    discardDraft: {}
  };

  const $ = (id) => document.getElementById(id);
  const wsUrlInput = $("wsUrlInput");
  const params = new URLSearchParams(location.search);
  const defaultProto = location.protocol === "https:" ? "wss:" : "ws:";
  wsUrlInput.value = `${defaultProto}//${location.host}/ws`;
  if (params.get("room")) $("joinRoomIdInput").value = params.get("room");
  if (params.get("code")) $("joinCodeInput").value = params.get("code");

  // Populate Hero Gem Legend
  const heroLegend = $("heroGemLegend");
  if (heroLegend) {
    heroLegend.innerHTML = ALL_TOKENS.map(t =>
      `<span class="gem-pill gem-${t}">${tokenSvg(t, 13)} ${GEM_META[t].name}</span>`
    ).join("");
  }

  const savedSession = (() => {
    try { return JSON.parse(sessionStorage.getItem("gemguild_session") || "null"); } catch { return null; }
  })();
  if (savedSession && savedSession.roomId && savedSession.reconnectToken) {
    $("btnRejoinLast").classList.remove("hidden");
  }

  function showToast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.classList.remove("hidden");
    clearTimeout(el._timer);
    el._timer = setTimeout(() => el.classList.add("hidden"), 3500);
  }

  function saveSession() {
    if (state.roomId && state.reconnectToken) {
      sessionStorage.setItem("gemguild_session", JSON.stringify({
        roomId: state.roomId,
        reconnectToken: state.reconnectToken,
        wsUrl: wsUrlInput.value.trim()
      }));
    }
  }

  function clearSession() {
    sessionStorage.removeItem("gemguild_session");
    $("btnRejoinLast").classList.add("hidden");
  }

  function ensureConnected(onReady) {
    const url = wsUrlInput.value.trim();
    if (state.ws && state.ws.readyState === WebSocket.OPEN) {
      onReady();
      return;
    }
    if (state.ws) {
      try { state.ws.close(); } catch {}
    }
    const ws = new WebSocket(url);
    state.ws = ws;
    $("connBadge").textContent = "连接中...";
    ws.onopen = () => {
      $("connBadge").textContent = "已连接";
      $("connBadge").className = "badge badge-ok";
      onReady();
    };
    ws.onclose = () => {
      $("connBadge").textContent = "已断开";
      $("connBadge").className = "badge badge-muted";
    };
    ws.onerror = () => showToast("WebSocket 连接失败，请检查地址");
    ws.onmessage = (ev) => {
      try {
        const msg = JSON.parse(ev.data);
        handleServerMessage(msg);
      } catch {}
    };
  }

  function sendMsg(payload) {
    ensureConnected(() => {
      state.ws.send(JSON.stringify({ protocolVersion: PROTOCOL_VERSION, ...payload }));
    });
  }

  function handleServerMessage(msg) {
    switch (msg.type) {
      case "room_created":
        state.roomId = msg.roomId;
        state.joinCode = msg.joinCode;
        state.seat = msg.seat;
        state.reconnectToken = msg.reconnectToken;
        state.seats = msg.seats;
        state.maxPlayers = msg.maxPlayers || 4;
        state.isPublic = msg.isPublic !== false;
        state.canStart = !!msg.canStart;
        saveSession();
        renderLobbyWaiting();
        break;
      case "room_list":
        renderRoomList(msg.rooms || []);
        break;
      case "join_accepted":
        state.roomId = msg.roomId;
        state.seat = msg.seat;
        state.reconnectToken = msg.reconnectToken;
        state.seats = msg.seats;
        state.maxPlayers = msg.maxPlayers || state.seats.length || 4;
        state.isPublic = msg.isPublic !== false;
        state.canStart = !!msg.canStart;
        saveSession();
        if (!state.snapshot) renderLobbyWaiting();
        break;
      case "lobby_updated":
        state.seats = msg.seats;
        state.maxPlayers = msg.maxPlayers || state.seats.length || 4;
        state.isPublic = msg.isPublic !== false;
        state.canStart = !!msg.canStart;
        state.rematchVotes = msg.rematchVotes || [];
        renderLobbyWaiting();
        break;
      case "start_game":
      case "snapshot":
        state.snapshot = msg.snapshot;
        state.seat = msg.snapshot.viewerSeat;
        state.seats = msg.seats || state.seats;
        state.rematchVotes = msg.rematchVotes || [];
        state.selectedGems = [];
        renderBoard();
        break;
      case "reject":
        showToast(`${msg.message || msg.code}`);
        break;
      case "room_closed":
        showToast(msg.reason || "房间已关闭");
        clearSession();
        resetToHome();
        break;
    }
  }

  function resetToHome() {
    state.roomId = null;
    state.joinCode = null;
    state.snapshot = null;
    $("lobbyView").classList.remove("hidden");
    $("boardView").classList.add("hidden");
    $("waitingPanel").classList.add("hidden");
    $("connectPanel").classList.remove("hidden");
    $("joinPanel").classList.remove("hidden");
    $("btnLeave").classList.add("hidden");
    $("gameOverModal").classList.add("hidden");
  }

  function renderRoomList(rooms) {
    const box = $("roomListBox");
    if (!rooms.length) {
      box.innerHTML = `<div class="muted">暂无房间，可点击上方“创建宝熊房间”（也可添加 AI 宝熊单人即开）。</div>`;
      return;
    }
    box.innerHTML = rooms.map(r => {
      const tag = r.isPublic ? `<span class="badge badge-ok">公开窝·免码</span>` : `<span class="badge badge-muted">私密窝·需码</span>`;
      const canQuickJoin = r.isPublic && r.status === "等待加入";
      const actionBtn = canQuickJoin
        ? `<button class="btn btn-primary btn-sm" data-quick-join="${r.roomId}">一键入座</button>`
        : `<button class="btn btn-secondary btn-sm" data-fill-room="${r.roomId}">填入房号</button>`;
      return `
        <div class="room-item">
          <span>${bearPatronSvg(15)} 房间 <strong>${r.roomId}</strong> ${r.hostName ? `(${r.hostName})` : ""} ${tag} · ${r.playerCount}/${r.maxPlayers} 人 · ${r.status}</span>
          ${actionBtn}
        </div>
      `;
    }).join("");

    box.querySelectorAll("[data-quick-join]").forEach(btn => {
      btn.onclick = () => sendMsg({
        type: "join",
        roomId: btn.dataset.quickJoin,
        joinCode: "",
        playerName: $("playerNameInput").value
      });
    });
    box.querySelectorAll("[data-fill-room]").forEach(btn => {
      btn.onclick = () => {
        $("joinRoomIdInput").value = btn.dataset.fillRoom;
        $("joinCodeInput").focus();
      };
    });
  }

  function renderLobbyWaiting() {
    $("lobbyView").classList.remove("hidden");
    $("boardView").classList.add("hidden");
    $("connectPanel").classList.add("hidden");
    $("joinPanel").classList.add("hidden");
    $("waitingPanel").classList.remove("hidden");
    $("btnLeave").classList.remove("hidden");
    $("lobbyRoomId").textContent = `${state.roomId}（${state.isPublic ? "公开窝" : "私密窝"} · 上限 ${state.maxPlayers} 人）`;

    const shareUrl = state.joinCode
      ? `${location.origin}/?room=${encodeURIComponent(state.roomId)}&code=${encodeURIComponent(state.joinCode)}`
      : `${location.origin}/?room=${encodeURIComponent(state.roomId)}`;
    $("joinCodeBox").innerHTML = state.joinCode
      ? `<div>房间号：<strong>${state.roomId}</strong> ｜ 加入码：<strong>${state.joinCode}</strong> ${state.isPublic ? '<span class="muted">(公开窝也可在大厅免码一键入座)</span>' : ""}</div>
         <button class="btn btn-secondary btn-sm" id="btnCopyShare">复制加入链接</button>`
      : `<div>房间号：<strong>${state.roomId}</strong>（你的席位：${(state.seat ?? 0) + 1}）</div>`;
    const copyBtn = $("btnCopyShare");
    if (copyBtn) {
      copyBtn.onclick = () => {
        navigator.clipboard?.writeText(shareUrl);
        showToast("已复制加入链接");
      };
    }

    const isHost = state.seat === 0;
    $("hostRoomControls").classList.toggle("hidden", !isHost);
    if (isHost) {
      $("lobbyMaxPlayersSelect").value = String(state.maxPlayers);
      $("lobbyPublicSelect").value = String(state.isPublic);
      const occupiedCount = state.seats.filter(s => s.occupied).length;
      $("btnAddAiNormal").disabled = occupiedCount >= state.maxPlayers;
      $("btnAddAiHard").disabled = occupiedCount >= state.maxPlayers;
    }

    $("seatsList").innerHTML = state.seats.map(s => {
      const isHard = s.aiDifficulty === "HARD";
      const avatar = s.occupied ? seatBearSvg(s.isAi, isHard, 16) : "";
      const aiBadge = s.isAi ? `<span class="badge badge-ai">AI·${isHard ? "熊大师" : "见习熊"}</span>` : "";
      const removeBtn = (isHost && s.occupied && s.seat !== 0)
        ? `<button class="btn btn-ghost btn-sm" data-remove-seat="${s.seat}">移除</button>`
        : "";
      return `
        <div class="seat-row">
          <span style="display:flex;align-items:center;gap:6px;">${avatar} 座位 ${s.seat + 1}：${s.occupied ? s.playerName : "空位"} ${aiBadge}</span>
          <div style="display:flex;align-items:center;gap:8px;">
            <span class="muted">${s.occupied ? (s.isAi ? "宝熊就绪" : (s.connected ? "在线" : "断线")) : "等待入座"}</span>
            ${removeBtn}
          </div>
        </div>
      `;
    }).join("");

    document.querySelectorAll("[data-remove-seat]").forEach(btn => {
      btn.onclick = () => sendMsg({
        type: "remove_seat",
        roomId: state.roomId,
        targetSeat: Number(btn.dataset.removeSeat)
      });
    });

    const activeCount = state.seats.filter(s => s.occupied).length;
    $("btnStartGame").disabled = !state.canStart;
    $("btnStartGame").textContent = state.canStart
      ? `开启宝熊寻晶之旅（当前 ${activeCount} 位）`
      : "开启对局（至少需要 2 位真人或 AI 宝熊）";
  }

  function calcPayment(self, card) {
    const spentGems = {};
    let goldNeeded = 0;
    for (const [color, raw] of Object.entries(card.cost || {})) {
      const disc = (self.discounts && self.discounts[color]) || 0;
      const net = Math.max(0, raw - disc);
      const avail = (self.tokens && self.tokens[color]) || 0;
      const paid = Math.min(net, avail);
      if (paid > 0) spentGems[color] = paid;
      goldNeeded += (net - paid);
    }
    const availGold = (self.tokens && self.tokens.GOLD) || 0;
    const shortfall = Math.max(0, goldNeeded - availGold);
    return {
      spentGems,
      spentGold: Math.min(goldNeeded, availGold),
      shortfall,
      affordable: shortfall === 0
    };
  }

  function gemPillHtml(color, label) {
    const lbl = (label !== undefined && label !== null && String(label).length > 0) ? `<span>${label}</span>` : "";
    return `<span class="gem-pill gem-${color}">${tokenSvg(color, 12)}${lbl}</span>`;
  }

  function renderBoard() {
    const snap = state.snapshot;
    if (!snap) return;
    $("lobbyView").classList.add("hidden");
    $("boardView").classList.remove("hidden");
    $("btnLeave").classList.remove("hidden");

    const isMyTurn = snap.status === "IN_PROGRESS" && snap.currentSeat === snap.viewerSeat;
    const currentSeatInfo = state.seats.find(s => s.seat === snap.currentSeat);
    const currentName = currentSeatInfo ? currentSeatInfo.playerName : `座位 ${snap.currentSeat + 1}`;
    const banner = $("turnBanner");
    banner.className = "turn-banner" + (isMyTurn ? " my-turn" : "");
    banner.innerHTML = crownSvg(16) + " " + (snap.status === "FINISHED"
      ? `寻晶落幕 · 第 ${snap.round} 轮（${snap.playerCount || 2}熊局）`
      : (isMyTurn
          ? `轮到你行动啦！（第 ${snap.round} 轮 · ${snap.playerCount || 2}熊局）`
          : `当前行动：【${currentName}】（第 ${snap.round} 轮 · ${snap.playerCount || 2}熊局）`));

    const disconnectedSeat = state.seats.find(s => s.occupied && !s.isAi && !s.connected);
    const discBanner = $("disconnectBanner");
    if (disconnectedSeat) {
      discBanner.textContent = `宝熊玩家 ${disconnectedSeat.playerName} 断线，已暂停对局并保留座位（最多120秒）`;
      discBanner.classList.remove("hidden");
    } else {
      discBanner.classList.add("hidden");
    }

    // Compact Multi-Player Opponents Strip
    const opponents = snap.opponents || [];
    $("opponentsStrip").innerHTML = opponents.map(opp => {
      const seatMeta = state.seats.find(s => s.seat === opp.seat);
      const isTurn = snap.status === "IN_PROGRESS" && snap.currentSeat === opp.seat;
      const isAi = !!(seatMeta && seatMeta.isAi);
      const isHard = !!(seatMeta && seatMeta.aiDifficulty === "HARD");
      const aiBadge = isAi
        ? `<span class="badge badge-ai">AI·${isHard ? "熊大师" : "见习熊"}</span>`
        : "";
      const totals = REGULAR_COLORS.map(c => {
        const tot = (opp.tokens[c] || 0) + (opp.discounts[c] || 0);
        return tot > 0 ? gemPillHtml(c, tot) : "";
      }).join("");
      const gold = (opp.tokens.GOLD || 0) > 0 ? gemPillHtml("GOLD", opp.tokens.GOLD) : "";
      return `<div class="opp-card ${isTurn ? "active-turn" : ""}">
        <div class="opp-card-head">
          <span style="display:flex;align-items:center;gap:4px;">${seatBearSvg(isAi, isHard, 14)} ${isTurn ? "▶ " : ""}${opp.name || `座位${opp.seat + 1}`} ${aiBadge}</span>
          <span style="display:flex;align-items:center;gap:3px;">${crownSvg(12)} ${opp.points} 分</span>
        </div>
        <div class="muted" style="margin:3px 0;">产业 ${opp.purchasedCount} · 预留 ${opp.reservedCount} · 晶币 ${Object.values(opp.tokens).reduce((a,b)=>a+b,0)}/10</div>
        <div class="cost-list">${totals}${gold || '<span class="muted">暂无晶币</span>'}</div>
      </div>`;
    }).join("");

    // Patrons (宝熊贵宾 + 头衔 + 专属小熊图标)
    $("patronsRow").innerHTML = snap.patrons.map(p => {
      const reqs = Object.entries(p.requirement).map(([c, n]) => gemPillHtml(c, n)).join("");
      const titleLine = p.title ? `<div class="patron-title">${p.title}</div>` : "";
      return `<div class="patron-chip">
        <div style="display:flex;align-items:center;gap:5px;">${bearPatronSvg(16)} <strong>${p.name}</strong> · ${p.points}分</div>
        ${titleLine}
        <div class="cost-list" style="margin-top:4px;">${reqs}</div>
      </div>`;
    }).join("") || `<span class="muted">本局宝熊贵宾已全部造访完毕</span>`;

    // Market (4 or 5 columns, zero horizontal scroll!)
    const slotsCount = snap.marketSlots || 4;
    const marketHtml = [3, 2, 1].map(tier => {
      const slots = snap.market[String(tier)] || [];
      const deckCount = (snap.deckCounts && snap.deckCounts[String(tier)]) || 0;
      const cardsHtml = slots.map((card, idx) => {
        if (!card) return `<div class="dev-card muted">空</div>`;
        const pay = calcPayment(snap.self, card);
        const statusBadge = pay.affordable
          ? `<span class="badge badge-buy">可买</span>`
          : `<span class="badge badge-short">差${pay.shortfall}</span>`;
        const costs = Object.entries(card.cost).map(([c, n]) => gemPillHtml(c, n)).join("");
        const ptsHtml = card.points > 0 ? `${crownSvg(12)} ${card.points}分` : `0分`;
        return `<div class="dev-card ${pay.affordable ? "affordable" : ""}" data-tier="${tier}" data-slot="${idx}">
          <div class="dev-card-top">
            <span style="display:flex;align-items:center;gap:3px;">${ptsHtml}</span>
            ${gemPillHtml(card.bonus, "")}
          </div>
          <div class="dev-card-title">
            <span class="card-flavor">${card.title}</span>
            ${statusBadge}
          </div>
          <div class="cost-list">${costs}</div>
        </div>`;
      }).join("");
      return `<div class="tier-block">
        <div class="tier-head">
          <strong style="display:flex;align-items:center;gap:5px;">${tierSvg(tier, 14)} ${TIER_NAMES[tier]}（余 ${deckCount} 张）</strong>
          <button class="btn btn-secondary btn-sm" style="padding:2px 8px;font-size:11px;" ${(!isMyTurn || deckCount === 0 || snap.self.reserved.length >= 3) ? "disabled" : ""} data-deck-reserve="${tier}">盲留牌顶</button>
        </div>
        <div class="tier-cards ${slotsCount === 5 ? "slots-5" : ""}">
          ${cardsHtml}
        </div>
      </div>`;
    }).join("");
    $("marketGrid").innerHTML = marketHtml;

    document.querySelectorAll(".dev-card[data-tier]").forEach(el => {
      el.onclick = () => {
        const tier = Number(el.dataset.tier);
        const slot = Number(el.dataset.slot);
        const card = snap.market[String(tier)][slot];
        if (card) openCardModal(card, { type: "public", tier, slot });
      };
    });
    document.querySelectorAll("[data-deck-reserve]").forEach(btn => {
      btn.onclick = () => sendAction({ type: "reserve_deck_top", tier: Number(btn.dataset.deckReserve) });
    });

    // Supply
    $("supplyList").innerHTML = ALL_TOKENS.map(tok => {
      const count = snap.supply[tok] || 0;
      const m = GEM_META[tok];
      const selCount = state.selectedGems.filter(c => c === tok).length;
      const disabled = tok === "GOLD" || !isMyTurn || snap.pendingPhase !== "NONE" || count === 0;
      return `<button class="supply-btn gem-${tok} ${selCount > 0 ? "selected" : ""}" ${disabled ? "disabled" : ""} data-gem="${tok}">
        <span class="supply-btn-main">
          ${tokenSvg(tok, 19)}
          <span>${count}</span>
          ${selCount > 0 ? `<span class="supply-sel">+${selCount}</span>` : ""}
        </span>
        <span class="supply-btn-name">${m.name}</span>
      </button>`;
    }).join("");

    document.querySelectorAll(".supply-btn[data-gem]").forEach(btn => {
      btn.onclick = () => toggleGemSelection(btn.dataset.gem);
    });
    renderGemSelectionControls(isMyTurn);

    // Action Log
    const logs = (snap.actionLog || []).slice().reverse();
    $("actionLogBox").innerHTML = logs.length
      ? logs.map(line => `<div class="log-entry">${line}</div>`).join("")
      : `<div class="muted">暂无记录</div>`;

    // Self
    $("selfName").textContent = snap.self.name || `座位 ${snap.viewerSeat + 1}`;
    $("selfScore").textContent = snap.self.points;
    $("selfPurchased").textContent = snap.self.purchasedCount;
    $("selfTokenCount").textContent = Object.values(snap.self.tokens).reduce((a, b) => a + b, 0);
    $("lastActionText").textContent = snap.lastActionSummary || "";
    const selfTotals = REGULAR_COLORS.map(c => {
      const tok = snap.self.tokens[c] || 0;
      const disc = snap.self.discounts[c] || 0;
      return gemPillHtml(c, `${tok + disc} (${tok}+${disc})`);
    }).join("") + gemPillHtml("GOLD", snap.self.tokens.GOLD || 0);
    const selfTokens = ALL_TOKENS.map(t => gemPillHtml(t, snap.self.tokens[t] || 0)).join("");
    const selfDiscs = REGULAR_COLORS.map(c => gemPillHtml(c, `+${snap.self.discounts[c] || 0}`)).join("");
    $("selfTokensRow").innerHTML = `
      <div style="width:100%;"><span class="muted" style="color:var(--primary);font-weight:700;">各色总计(晶币+折扣)：</span><div class="cost-list" style="margin-top:4px;">${selfTotals}</div></div>
      <div><span class="muted">晶币：</span>${selfTokens}</div>
      <div><span class="muted">产业折扣：</span>${selfDiscs}</div>
    `;

    $("selfReservedRow").innerHTML = snap.self.reserved.map(card => {
      const pay = calcPayment(snap.self, card);
      const statusBadge = pay.affordable
        ? `<span class="badge badge-buy">可买</span>`
        : `<span class="badge badge-short">差${pay.shortfall}</span>`;
      const costs = Object.entries(card.cost).map(([c, n]) => gemPillHtml(c, n)).join("");
      return `<div class="dev-card ${pay.affordable ? "affordable" : ""}" style="min-width:175px;" data-reserved-id="${card.id}">
        <div class="dev-card-top"><span>${card.points} 分</span>${gemPillHtml(card.bonus, "+1")}</div>
        <div class="dev-card-title"><span>${card.title}</span>${statusBadge}</div>
        <div class="cost-list">${costs}</div>
      </div>`;
    }).join("") || `<span class="muted">暂无预留产业牌</span>`;

    document.querySelectorAll("[data-reserved-id]").forEach(el => {
      el.onclick = () => {
        const card = snap.self.reserved.find(c => c.id === el.dataset.reservedId);
        if (card) openCardModal(card, { type: "reserved", cardId: card.id });
      };
    });

    if (isMyTurn && snap.pendingPhase === "DISCARD_TOKENS") {
      openDiscardModal();
    } else {
      $("discardModal").classList.add("hidden");
    }

    if (isMyTurn && snap.pendingPhase === "SELECT_PATRON") {
      openPatronModal();
    } else {
      $("patronModal").classList.add("hidden");
    }

    if (snap.status === "FINISHED") {
      openGameOverModal();
    } else {
      $("gameOverModal").classList.add("hidden");
    }
  }

  function toggleGemSelection(color) {
    const snap = state.snapshot;
    const sel = state.selectedGems;
    const countSame = sel.filter(c => c === color).length;
    if (sel.length === 1 && sel[0] === color && (snap.supply[color] || 0) >= 4) {
      state.selectedGems = [color, color];
    } else if (countSame > 0) {
      state.selectedGems = sel.filter(c => c !== color);
    } else if (sel.length === 2 && sel[0] === sel[1]) {
      state.selectedGems = [color];
    } else if (sel.length < 3) {
      state.selectedGems = [...sel, color];
    }
    renderBoard();
  }

  function renderGemSelectionControls(isMyTurn) {
    const snap = state.snapshot;
    const sel = state.selectedGems;
    const availColors = REGULAR_COLORS.filter(c => (snap.supply[c] || 0) > 0);
    const expectedDiff = Math.min(3, availColors.length);
    const isValidSame = sel.length === 2 && sel[0] === sel[1] && (snap.supply[sel[0]] || 0) >= 4;
    const isValidDiff = sel.length > 0 && new Set(sel).size === sel.length && sel.length === expectedDiff;

    $("gemSelectionText").innerHTML = sel.length === 0
      ? "点击宝晶采集：拿3色不同，或同色2枚（库存≥4）"
      : `已选：${sel.map(c => gemPillHtml(c, GEM_META[c].short)).join(" ")}`;
    $("btnConfirmGems").disabled = !isMyTurn || snap.pendingPhase !== "NONE" || !(isValidSame || isValidDiff);
    $("btnPassTurn").disabled = !isMyTurn || snap.pendingPhase !== "NONE";
  }

  function openCardModal(card, target) {
    state.modalCardTarget = target;
    const snap = state.snapshot;
    const isMyTurn = snap.status === "IN_PROGRESS" && snap.currentSeat === snap.viewerSeat && snap.pendingPhase === "NONE";
    const pay = calcPayment(snap.self, card);
    const payPills = Object.entries(pay.spentGems).map(([c, n]) => gemPillHtml(c, n)).join(" ")
      + (pay.spentGold > 0 ? " " + gemPillHtml("GOLD", pay.spentGold) : "");
    $("modalCardTitle").innerHTML = `${tierSvg(card.tier, 18)} ${card.title}（${TIER_NAMES[card.tier] || `${card.tier}级`} · ${card.points}分）`;
    $("modalCardBody").innerHTML = `
      <p>产出折扣：${gemPillHtml(card.bonus, `${GEM_META[card.bonus].name} +1`)}</p>
      <p>原始费用：${Object.entries(card.cost).map(([c, n]) => gemPillHtml(c, `${GEM_META[c].short} ${n}`)).join(" ")}</p>
      <p>实付明细：${payPills.trim() || '<span style="color:#4ade80;font-weight:700;">免费（产业折扣已全额抵扣）</span>'}</p>
      <p>${pay.affordable ? "✅ 当前宝晶与蜜珀金足以购买" : `❌ 资源不足（还差 ${pay.shortfall} 枚）`}</p>
    `;
    $("btnModalBuy").disabled = !isMyTurn || !pay.affordable;
    $("btnModalReserve").classList.toggle("hidden", target.type !== "public");
    $("btnModalReserve").disabled = !isMyTurn || snap.self.reserved.length >= 3;
    $("cardModal").classList.remove("hidden");
  }

  function openDiscardModal() {
    const self = state.snapshot.self;
    const total = Object.values(self.tokens).reduce((a, b) => a + b, 0);
    const excess = total - 10;
    state.discardDraft = {};
    ALL_TOKENS.forEach(t => state.discardDraft[t] = 0);
    $("discardPrompt").textContent = `你当前持有 ${total} 枚宝晶/蜜珀金，请退还 ${excess} 枚：`;
    const renderControls = () => {
      const picked = Object.values(state.discardDraft).reduce((a, b) => a + b, 0);
      $("discardControls").innerHTML = ALL_TOKENS.filter(t => (self.tokens[t] || 0) > 0).map(t => `
        <div class="discard-row">
          <span>${gemPillHtml(t, `${GEM_META[t].name} 持有 ${self.tokens[t]}`)}</span>
          <div>
            <button class="btn btn-ghost btn-sm" data-d-minus="${t}">-</button>
            <strong style="margin:0 8px;">${state.discardDraft[t]}</strong>
            <button class="btn btn-ghost btn-sm" data-d-plus="${t}">+</button>
          </div>
        </div>
      `).join("");
      $("btnConfirmDiscard").disabled = picked !== excess;
      document.querySelectorAll("[data-d-minus]").forEach(b => b.onclick = () => {
        const t = b.dataset.dMinus;
        if (state.discardDraft[t] > 0) { state.discardDraft[t]--; renderControls(); }
      });
      document.querySelectorAll("[data-d-plus]").forEach(b => b.onclick = () => {
        const t = b.dataset.dPlus;
        if (state.discardDraft[t] < (self.tokens[t] || 0)) { state.discardDraft[t]++; renderControls(); }
      });
    };
    renderControls();
    $("discardModal").classList.remove("hidden");
  }

  function openPatronModal() {
    const patrons = state.snapshot.eligiblePatrons || [];
    $("patronChoices").innerHTML = patrons.map(p => `
      <button class="btn btn-secondary" data-patron-id="${p.id}">
        ${bearPatronSvg(16)} ${p.name}${p.title ? ` · ${p.title}` : ""}（+${p.points}分）
      </button>
    `).join("");
    document.querySelectorAll("[data-patron-id]").forEach(b => b.onclick = () => {
      sendAction({ type: "select_patron", patronId: b.dataset.patronId });
    });
    $("patronModal").classList.remove("hidden");
  }

  function openGameOverModal() {
    const snap = state.snapshot;
    const winners = snap.winnerSeats || (snap.winnerSeat !== null ? [snap.winnerSeat] : []);
    const iWon = winners.includes(snap.viewerSeat);
    const title = winners.length > 1
      ? (iWon ? "并列加冕璀璨熊王！" : "平局加冕")
      : (iWon ? "恭喜加冕璀璨熊王！" : "宝熊对局结束");
    $("gameOverTitle").innerHTML = `${crownSvg(22)} ${title}`;

    const allStandings = [
      { seat: snap.self.seat, name: snap.self.name || "我", points: snap.self.points, purchasedCount: snap.self.purchasedCount },
      ...(snap.opponents || [])
    ].sort((a, b) => (b.points - a.points) || (a.purchasedCount - b.purchasedCount));

    const rowsHtml = allStandings.map((p, i) =>
      `<p>${i + 1}. <strong>${p.name}</strong>：${p.points} 分（产业 ${p.purchasedCount} 张）${winners.includes(p.seat) ? ` ${crownSvg(15)}` : ""}</p>`
    ).join("");

    const totalPlayers = snap.playerCount || allStandings.length;
    $("gameOverBody").innerHTML = `
      ${rowsHtml}
      <p class="muted">${snap.lastActionSummary || ""}</p>
      <p class="muted">再来一局就绪：${state.rematchVotes.length} / ${totalPlayers}（AI 宝熊自动同意）</p>
    `;
    $("btnRematch").disabled = state.rematchVotes.includes(snap.viewerSeat);
    $("gameOverModal").classList.remove("hidden");
  }

  function sendAction(action) {
    const snap = state.snapshot;
    if (!snap) return;
    const actionId = `web-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
    sendMsg({
      type: "action",
      roomId: state.roomId,
      matchId: snap.matchId,
      actionId,
      expectedRevision: snap.revision,
      action
    });
  }

  // Event bindings
  $("btnCreateRoom").onclick = () => sendMsg({
    type: "create_room",
    playerName: $("playerNameInput").value,
    maxPlayers: Number($("maxPlayersSelect").value),
    isPublic: $("roomPublicSelect").value === "true"
  });
  $("btnRefreshRooms").onclick = () => sendMsg({ type: "list_rooms" });
  $("btnJoinRoom").onclick = () => sendMsg({
    type: "join",
    roomId: $("joinRoomIdInput").value.trim(),
    joinCode: $("joinCodeInput").value.trim(),
    playerName: $("playerNameInput").value
  });
  $("btnAddAiNormal").onclick = () => sendMsg({ type: "add_ai", roomId: state.roomId, difficulty: "NORMAL" });
  $("btnAddAiHard").onclick = () => sendMsg({ type: "add_ai", roomId: state.roomId, difficulty: "HARD" });
  const pushLobbyConfig = () => sendMsg({
    type: "update_room_config",
    roomId: state.roomId,
    maxPlayers: Number($("lobbyMaxPlayersSelect").value),
    isPublic: $("lobbyPublicSelect").value === "true"
  });
  $("lobbyMaxPlayersSelect").onchange = pushLobbyConfig;
  $("lobbyPublicSelect").onchange = pushLobbyConfig;

  $("btnRejoinLast").onclick = () => {
    if (!savedSession) return;
    if (savedSession.wsUrl) wsUrlInput.value = savedSession.wsUrl;
    sendMsg({ type: "rejoin", roomId: savedSession.roomId, reconnectToken: savedSession.reconnectToken });
  };
  $("btnStartGame").onclick = () => sendMsg({ type: "start_game", roomId: state.roomId });
  $("btnLeave").onclick = () => {
    if (state.roomId) sendMsg({ type: "leave", roomId: state.roomId });
    clearSession();
    resetToHome();
  };
  $("btnGameOverLeave").onclick = () => $("btnLeave").click();
  $("btnConfirmGems").onclick = () => {
    const sel = state.selectedGems;
    if (sel.length === 2 && sel[0] === sel[1]) {
      sendAction({ type: "take_2_same", color: sel[0] });
    } else {
      sendAction({ type: "take_3_different", colors: sel });
    }
  };
  $("btnClearGems").onclick = () => { state.selectedGems = []; renderBoard(); };
  $("btnPassTurn").onclick = () => sendAction({ type: "pass_turn" });

  $("btnModalClose").onclick = () => $("cardModal").classList.add("hidden");
  $("btnModalBuy").onclick = () => {
    const t = state.modalCardTarget;
    $("cardModal").classList.add("hidden");
    if (t.type === "public") sendAction({ type: "buy_public", tier: t.tier, slotIndex: t.slot });
    else sendAction({ type: "buy_reserved", cardId: t.cardId });
  };
  $("btnModalReserve").onclick = () => {
    const t = state.modalCardTarget;
    $("cardModal").classList.add("hidden");
    if (t.type === "public") sendAction({ type: "reserve_public", tier: t.tier, slotIndex: t.slot });
  };
  $("btnConfirmDiscard").onclick = () => sendAction({ type: "discard_tokens", tokens: state.discardDraft });
  $("btnRematch").onclick = () => sendMsg({ type: "rematch", roomId: state.roomId, matchId: state.snapshot.matchId });
  $("btnRules").onclick = () => $("rulesModal").classList.remove("hidden");
  $("btnCloseRules").onclick = () => $("rulesModal").classList.add("hidden");
})();
