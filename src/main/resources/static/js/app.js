
/* Andre browser UI: plain JavaScript, no external dependencies. */
(() => {
  'use strict';

  const $ = (id) => document.getElementById(id);
  const sidebar = $('sidebar'), overlay = $('overlay'), toggle = $('toggle-sidebar');
  const welcome = $('welcome'), messages = $('messages'), input = $('message-input');
  const form = $('chat-form'), sendButton = $('send-button'), main = $('main-area');
  const dialog = $('settings-dialog');

  // ==========================================
// 채팅 화면 무조건 맨 아래로 이동
// ==========================================
  function scrollToBottom() {

    const moveToBottom = () => {

      // 실제 채팅 영역을 맨 아래로 이동
      main.scrollTop = main.scrollHeight;

      // 브라우저 전체 화면이 스크롤되는 경우도 처리
      window.scrollTo({
        top: document.documentElement.scrollHeight,
        behavior: 'instant'
      });
    };

    // 즉시 이동
    moveToBottom();

    // 화면이 다시 그려진 뒤 한 번 더 이동
    requestAnimationFrame(() => {
      moveToBottom();

      // 레이아웃 계산이 끝난 뒤 최종 이동
      requestAnimationFrame(moveToBottom);
    });
  }

  const STORAGE = 'andre-conversations-v1', THEME = 'andre-theme-v1';
  const MEMORY_STORAGE = 'andre-memory-v1';

  function loadMemory() {
    try {
      const saved = JSON.parse(localStorage.getItem(MEMORY_STORAGE));
      return Array.isArray(saved) ? saved : [];
    } catch {
      return [];
    }
  }

  function saveMemory(memory) {
    try {
      localStorage.setItem(MEMORY_STORAGE, JSON.stringify(memory));
    } catch {
      // 저장 공간이 부족하거나 차단된 경우
    }
  }

  // 일반 대화에서 장기 기억 후보를 자동 추출
  async function extractAutomaticMemory(message) {
    try {
      const response = await fetch('/api/memory/extract', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message,
          memory: loadMemory()
        })
      });

      if (!response.ok) return;

      const data = await response.json();
      if (!Array.isArray(data.facts)) return;

      const memory = loadMemory();
      let changed = false;

      for (const fact of data.facts) {
        if (typeof fact !== 'string') continue;

        const value = fact.trim();
        if (!value || memory.includes(value)) continue;

        memory.push(value);
        changed = true;
      }

      if (changed) {
        saveMemory(memory);
      }
    } catch (error) {
      console.warn('자동 기억 추출 실패:', error);
    }
  }


  let conversations = loadConversations();
  let currentId = null, busy = false;

  function loadConversations() {
    try {
      const value = JSON.parse(localStorage.getItem(STORAGE));
      return Array.isArray(value) ? value : [];
    } catch {
      return [];
    }
  }

  function persist() {
    try {
      localStorage.setItem(STORAGE, JSON.stringify(conversations.slice(0, 30)));
    } catch {
      /* Browser storage may be disabled or full. Chat remains usable. */
    }
  }

  function openSidebar() {
    sidebar.classList.add('is-open');
    overlay.hidden = false;
    toggle.setAttribute('aria-expanded', 'true');
  }

  function closeSidebar() {
    sidebar.classList.remove('is-open');
    overlay.hidden = true;
    toggle.setAttribute('aria-expanded', 'false');
  }

  toggle.addEventListener('click', () =>
      sidebar.classList.contains('is-open') ? closeSidebar() : openSidebar()
  );

  $('close-sidebar').addEventListener('click', closeSidebar);
  overlay.addEventListener('click', closeSidebar);

  function activeConversation() {
    return conversations.find((c) => c.id === currentId);
  }

  function newChat() {
    if (busy) return;
    currentId = null;
    render();
    closeSidebar();
    input.focus();
  }

  $('new-chat').addEventListener('click', newChat);
  $('top-new-chat').addEventListener('click', newChat);


  // ==========================================
  // 대화 기록 표시 + 개별 삭제 기능
  // ==========================================
  function renderHistory() {
    const root = $('history');
    root.replaceChildren();

    if (!conversations.length) {
      const p = document.createElement('p');
      p.className = 'muted';
      p.textContent = '저장된 대화가 없습니다.';
      root.append(p);
      return;
    }

    for (const c of conversations) {

      // 대화 기록 한 줄
      const item = document.createElement('div');
      item.className = 'history-item';

      // 대화 선택 버튼
      const button = document.createElement('button');
      button.type = 'button';
      button.className =
          'history-entry' +
          (c.id === currentId ? ' active' : '');

      button.textContent = c.title || '새 대화';
      button.title = c.title || '새 대화';

      button.addEventListener('click', () => {
        if (busy) return;

        currentId = c.id;
        render();
        closeSidebar();
      });

      // 개별 삭제 버튼
      const deleteButton = document.createElement('button');
      deleteButton.type = 'button';
      deleteButton.className = 'history-delete';
      deleteButton.textContent = '🗑';
      deleteButton.title = '이 대화 삭제';
      deleteButton.setAttribute(
          'aria-label',
          `${c.title || '새 대화'} 삭제`
      );

      deleteButton.addEventListener('click', (event) => {
        event.stopPropagation();

        if (busy) {
          alert('답변이 완료된 후 삭제할 수 있습니다.');
          return;
        }

        const confirmed = confirm(
            `"${c.title || '새 대화'}"\n\n` +
            '이 대화 기록만 삭제할까요?\n' +
            '삭제한 대화는 복구할 수 없습니다.'
        );

        if (!confirmed) return;

        // 선택한 대화만 삭제
        conversations = conversations.filter(
            conversation => conversation.id !== c.id
        );

        // 현재 보고 있던 대화를 삭제한 경우
        if (currentId === c.id) {
          currentId = null;
        }

        // 변경 사항 저장 후 화면 갱신
        persist();
        render();
      });

      item.append(button, deleteButton);
      root.append(item);
    }
  }


  function renderMessageText(element, text, role) {
    element.replaceChildren();

    if (role !== 'assistant') {
      element.textContent = text;
      return;
    }

    // 굵은 글씨와 인라인 코드 처리
    const pattern = /(\*\*([^*\n]+)\*\*|`([^`\n]+)`)/g;
    let lastIndex = 0;
    let match;

    while ((match = pattern.exec(text)) !== null) {
      if (match.index > lastIndex) {
        element.append(
            document.createTextNode(text.slice(lastIndex, match.index))
        );
      }

      if (match[2] !== undefined) {
        const strong = document.createElement('strong');
        strong.textContent = match[2];
        element.append(strong);
      } else {
        const code = document.createElement('code');
        code.textContent = match[3];
        element.append(code);
      }

      lastIndex = pattern.lastIndex;
    }

    if (lastIndex < text.length) {
      element.append(
          document.createTextNode(text.slice(lastIndex))
      );
    }
  }

  function addMessage(role, text, pending = false) {
    const article = document.createElement('article');
    article.className = `message ${role}${pending ? ' pending' : ''}`;

    if (role === 'assistant') {
      const avatar = document.createElement('div');
      avatar.className = 'message-avatar';

      const img = document.createElement('img');
      img.src = 'images/andre.png';
      img.alt = 'Andre';

      avatar.append(img);
      article.append(avatar);
    }

    const body = document.createElement('div');
    body.className = 'message-content';
    renderMessageText(body, text, role);

    article.append(body);
    messages.append(article);

    // 새로운 메시지가 추가되면 아래로 이동
    scrollToBottom();

    return { article, body };
  }

  function render() {
    const c = activeConversation();
    messages.replaceChildren();

    welcome.hidden = !!(c && c.messages.length);
    messages.hidden = !(c && c.messages.length);

    if (c) {
      for (const item of c.messages) {
        const el = addMessage(item.role, item.text);
        if (item.role === 'assistant') {
          attachCopy(el.article, item.text);
        }
      }
    }

    renderHistory();

    // 화면을 다시 그린 뒤 최신 메시지로 이동
    scrollToBottom();
  }

  function attachCopy(article, text) {
    const btn = document.createElement('button');
    btn.className = 'copy-answer';
    btn.textContent = '⧉ 답변 복사';

    btn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(text);
        btn.textContent = '✓ 복사됨';
      } catch {
        btn.textContent = '복사할 수 없습니다';
      }
    });

    article.querySelector('.message-content').append(btn);
  }

  async function sendMessage(text) {
    const message = text.trim();
    if (!message || busy) return;

    // 사용자가 명시적으로 요청한 정보 기억
    const memoryMatch = message.match(/^기억해\s*줘[.!,:]?\s*(.+)$/s);

    if (memoryMatch) {
      const memory = loadMemory();
      const fact = memoryMatch[1].trim();

      if (fact && !memory.includes(fact)) {
        memory.push(fact);
        saveMemory(memory);
      }
    }

    let c = activeConversation();

    if (!c) {
      c = {
        id: `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
        title: message.slice(0, 35),
        messages: []
      };
      conversations.unshift(c);
      currentId = c.id;
    }

    // 현재 질문을 추가하기 전에 이전 대화 기록 준비
    const history = c.messages
        .filter(item =>
            (item.role === 'user' || item.role === 'assistant') &&
            typeof item.text === 'string' &&
            item.text.trim()
        )
        .slice(-20)
        .map(item => ({
          role: item.role,
          content: item.text
        }));

    c.messages.push({ role: 'user', text: message });
    persist();
    render();

    input.value = '';
    resize();
    busy = true;
    sendButton.disabled = true;

    const pending = addMessage(
        'assistant',
        'Andre가 답변을 생각하고 있어요…',
        true
    );

    try {
      const response = await fetch('/api/chat', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          message,
          history,
          memory: loadMemory()
        })
      });

      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }

      const data = await response.json();

      if (typeof data.answer !== 'string' || !data.answer.trim()) {
        throw new Error('빈 응답');
      }

      c.messages.push({ role: 'assistant', text: data.answer });
      persist();
      render();

// Andre 답변 출력 후 맨 아래로 이동
      scrollToBottom();

      await extractAutomaticMemory(message);

    } catch (error) {
      pending.article.classList.remove('pending');
      pending.body.classList.add('message-error');
      pending.body.textContent =
          `답변을 받지 못했어요. Spring Boot(8081)와 Ollama가 실행 중인지 확인해 주세요. (${error.message})`;

    } finally {
      busy = false;
      sendButton.disabled = false;
      input.focus();
    }
  }

  form.addEventListener('submit', (event) => {
    event.preventDefault();
    sendMessage(input.value);
  });

  input.addEventListener('keydown', (event) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
      event.preventDefault();
      form.requestSubmit();
    }
  });

  function resize() {
    input.style.height = 'auto';
    input.style.height = Math.min(input.scrollHeight, 190) + 'px';
  }

  input.addEventListener('input', resize);

  document.querySelectorAll('[data-prompt]').forEach((btn) =>
      btn.addEventListener('click', () => sendMessage(btn.dataset.prompt))
  );

  // ==========================================
  // 공통 기억 목록 표시 및 삭제
  // ==========================================
  function renderMemoryList() {
    const root = $('memory-list');
    if (!root) return;

    const memory = loadMemory();
    root.replaceChildren();

    if (!memory.length) {
      const empty = document.createElement('p');
      empty.className = 'muted';
      empty.textContent = '저장된 기억이 없습니다.';
      root.append(empty);
      return;
    }

    memory.forEach((fact, index) => {
      const item = document.createElement('div');
      item.className = 'memory-item';

      const label = document.createElement('span');
      label.textContent = fact;

      const remove = document.createElement('button');
      remove.type = 'button';
      remove.className = 'secondary-button danger';
      remove.textContent = '삭제';

      remove.addEventListener('click', () => {
        const updated = loadMemory();
        updated.splice(index, 1);
        saveMemory(updated);
        renderMemoryList();
      });

      item.append(label, remove);
      root.append(item);
    });
  }

  // ==========================================
  // 공통 기억 추가
  // ==========================================
  const addMemoryButton = $('add-memory');

  if (addMemoryButton) {
    addMemoryButton.addEventListener('click', () => {
      const memoryInput = $('memory-input');
      if (!memoryInput) return;

      const fact = memoryInput.value.trim();
      if (!fact) return;

      const memory = loadMemory();

      if (!memory.includes(fact)) {
        memory.push(fact);
        saveMemory(memory);
      }

      memoryInput.value = '';
      renderMemoryList();
    });
  }


  // ==========================================
  // 과거 채팅 분석 + 중복 기억 정리
  // ==========================================

  let memoryTaskRunning = false;

  // 기존 기억 관리 화면 아래에 버튼 추가
  const memoryTools = document.createElement('div');

  memoryTools.style.cssText =
      'display:flex;flex-wrap:wrap;gap:8px;margin:12px 0;';

  const scanButton = document.createElement('button');
  scanButton.type = 'button';
  scanButton.className = 'secondary-button';
  scanButton.textContent = '과거 채팅 분석';

  const organizeButton = document.createElement('button');
  organizeButton.type = 'button';
  organizeButton.className = 'secondary-button';
  organizeButton.textContent = '중복 기억 정리';

  const memoryStatus = document.createElement('p');
  memoryStatus.className = 'muted';
  memoryStatus.style.cssText =
      'width:100%;white-space:pre-wrap;';

  memoryTools.append(
      scanButton,
      organizeButton,
      memoryStatus
  );

  const memoryListNode = $('memory-list');

  if (memoryListNode) {
    memoryListNode.after(memoryTools);
  }

  // ==========================================
  // 기억 중복 비교용 문자열 정리
  // ==========================================
  function normalizeFact(text) {
    return String(text || '')
        .normalize('NFKC')
        .toLowerCase()
        .replace(/[\s.,!?。！？，~]+/g, '')
        .replace(/^(사용자는|사용자가|나는|내가)/, '');
  }

  // ==========================================
  // 기억 API 요청
  // ==========================================
  async function postMemoryApi(path, payload) {

    const response = await fetch(path, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify(payload)
    });

    if (!response.ok) {
      throw new Error('HTTP ' + response.status);
    }

    return response.json();
  }

  // ==========================================
  // 버튼 작업 상태
  // ==========================================
  function setMemoryTaskState(running, status) {

    memoryTaskRunning = running;

    scanButton.disabled = running;
    organizeButton.disabled = running;

    memoryStatus.textContent = status;
  }

  // ==========================================
  // 과거 채팅 분석 버튼
  // ==========================================
  scanButton.addEventListener('click', async () => {

    if (memoryTaskRunning) return;

    // 저장된 채팅에서 사용자 메시지만 수집
    const all = conversations
        .flatMap(c =>
            Array.isArray(c.messages) ? c.messages : []
        )
        .filter(m =>
            m.role === 'user' &&
            typeof m.text === 'string' &&
            m.text.trim().length >= 8
        )
        .map(m => m.text.trim());

    // 동일한 메시지 제거, 최대 40개
    const unique = [...new Set(all)]
        .slice(-40)
        .reverse();

    if (!unique.length) {
      memoryStatus.textContent =
          '분석할 이전 사용자 메시지가 없습니다.';
      return;
    }

    const proceed = confirm(
        '기존 채팅의 사용자 메시지 ' +
        unique.length +
        '개를 분석할까요?\n\n' +
        'Ollama 호출로 시간이 걸릴 수 있습니다.\n' +
        '기존 채팅과 기억은 삭제하지 않습니다.'
    );

    if (!proceed) return;

    setMemoryTaskState(
        true,
        '과거 메시지 분석 준비 중…'
    );

    const proposed = [];
    const known = new Set(
        loadMemory().map(normalizeFact)
    );

    let failures = 0;

    try {

      for (let i = 0; i < unique.length; i++) {

        memoryStatus.textContent =
            `과거 메시지 분석 중… ${i + 1}/${unique.length}\n` +
            '브라우저를 닫지 마세요.';

        try {

          const data = await postMemoryApi(
              '/api/memory/extract',
              {
                message: unique[i],
                memory: [
                  ...loadMemory(),
                  ...proposed
                ]
              }
          );

          const facts = Array.isArray(data.facts)
              ? data.facts
              : [];

          for (const fact of facts) {

            if (typeof fact !== 'string') continue;

            const value = fact.trim();
            const key = normalizeFact(value);

            if (!value || !key || known.has(key)) {
              continue;
            }

            known.add(key);
            proposed.push(value);
          }

        } catch (error) {
          failures++;
          console.warn(
              '과거 기억 분석 실패:',
              error
          );
        }
      }

      if (!proposed.length) {
        memoryStatus.textContent =
            '분석 완료. 새로운 기억 후보가 없습니다.\n' +
            `요청 오류: ${failures}건`;
        return;
      }

      // 후보를 먼저 보여주고 사용자 승인받기
      const preview = proposed
          .slice(0, 12)
          .map(f => '• ' + f)
          .join('\n');

      const approved = confirm(
          '분석 완료!\n\n' +
          '새로운 기억 후보 ' +
          proposed.length +
          '개를 찾았습니다.\n\n' +
          preview +
          (
              proposed.length > 12
                  ? `\n… 외 ${proposed.length - 12}개`
                  : ''
          ) +
          '\n\n이 기억들을 추가할까요?'
      );

      if (approved) {

        const current = loadMemory();

        const keys = new Set(
            current.map(normalizeFact)
        );

        for (const fact of proposed) {

          const key = normalizeFact(fact);

          if (!keys.has(key)) {
            current.push(fact);
            keys.add(key);
          }
        }

        saveMemory(current);
        renderMemoryList();
      }

      memoryStatus.textContent = approved
          ? `새 기억 후보 ${proposed.length}개를 추가했습니다.`
          : '기억 추가를 취소했습니다. 기존 기억은 유지됩니다.';

    } catch (error) {

      memoryStatus.textContent =
          '과거 채팅 분석 실패: ' + error.message;

    } finally {

      setMemoryTaskState(
          false,
          memoryStatus.textContent
      );
    }
  });

  // ==========================================
  // 중복 기억 정리 버튼
  // ==========================================
  organizeButton.addEventListener('click', async () => {

    if (memoryTaskRunning) return;

    const original = loadMemory();

    if (original.length < 2) {
      memoryStatus.textContent =
          '정리할 기억이 두 개 이상 있어야 합니다.';
      return;
    }

    setMemoryTaskState(
        true,
        '기억 통합안을 만드는 중…'
    );

    try {

      const data = await postMemoryApi(
          '/api/memory/organize',
          {
            memory: original
          }
      );

      const proposed = Array.isArray(data.facts)
          ? data.facts.filter(f =>
              typeof f === 'string' && f.trim()
          )
          : [];

      if (!proposed.length) {
        memoryStatus.textContent =
            '정리 결과를 받지 못했습니다.\n' +
            '기존 기억은 유지됩니다.';
        return;
      }

      // 기존 기억과 정리안을 비교해서 표시
      const oldText = original
          .map(f => '• ' + f)
          .join('\n');

      const newText = proposed
          .map(f => '• ' + f)
          .join('\n');

      const approved = confirm(
          '기억 정리 미리보기\n\n' +
          `[현재 기억 ${original.length}개]\n` +
          oldText +
          '\n\n' +
          `[정리안 ${proposed.length}개]\n` +
          newText +
          '\n\n정리안으로 교체할까요?\n' +
          '취소하면 기존 기억은 유지됩니다.'
      );

      if (approved) {

        // 분석 중 기억이 바뀌었다면 덮어쓰지 않음
        if (
            JSON.stringify(loadMemory()) !==
            JSON.stringify(original)
        ) {
          memoryStatus.textContent =
              '분석 중 기억이 변경되어 교체하지 않았습니다.';
          return;
        }

        saveMemory(proposed);
        renderMemoryList();
      }

      memoryStatus.textContent = approved
          ? '승인한 기억 정리안을 적용했습니다.'
          : '기존 기억을 유지했습니다.';

    } catch (error) {

      memoryStatus.textContent =
          '기억 정리 요청 실패: ' +
          error.message +
          '\n기존 기억은 유지됩니다.';

    } finally {

      setMemoryTaskState(
          false,
          memoryStatus.textContent
      );
    }
  });


  // ==========================================
  // 설정창
  // ==========================================
  function openSettings() {
    closeSidebar();
    renderMemoryList();
    dialog.showModal();
  }

  $('open-settings').addEventListener('click', openSettings);
  $('top-settings').addEventListener('click', openSettings);
  $('close-settings').addEventListener('click', () => dialog.close());
  $('done-settings').addEventListener('click', () => dialog.close());

  dialog.addEventListener('click', (e) => {
    if (e.target === dialog) dialog.close();
  });

  // ==========================================
  // 테마
  // ==========================================
  function setTheme(value) {
    const theme = value === 'light' ? 'light' : 'dark';

    document.documentElement.dataset.theme = theme;

    document.querySelectorAll('[data-theme-choice]').forEach((b) =>
        b.classList.toggle('selected', b.dataset.themeChoice === theme)
    );

    try {
      localStorage.setItem(THEME, theme);
    } catch {}
  }

  document.querySelectorAll('[data-theme-choice]').forEach((btn) =>
      btn.addEventListener('click', () => setTheme(btn.dataset.themeChoice))
  );

  try {
    setTheme(localStorage.getItem(THEME) || 'dark');
  } catch {
    setTheme('dark');
  }

  // ==========================================
  // 서버 연결 확인
  // ==========================================
  $('test-connection').addEventListener('click', async () => {
    const result = $('connection-result');
    result.textContent = '서버 연결을 확인하는 중…';

    try {
      const response = await fetch('/api/chat', { method: 'GET' });

      result.textContent = response.status === 405
          ? '✓ Spring Boot API 주소에 접근할 수 있어요. AI 응답은 채팅으로 확인해 주세요.'
          : `서버 응답: HTTP ${response.status}. AI 동작 여부는 채팅으로 확인해 주세요.`;

    } catch {
      result.textContent =
          '연결 실패. Spring Boot가 실행 중인지 확인해 주세요.';
    }
  });

  // ==========================================
  // 대화 기록 삭제
  // ==========================================
  $('clear-history').addEventListener('click', () => {
    if (!confirm('이 브라우저에 저장된 Andre 대화 기록을 모두 삭제할까요?')) {
      return;
    }

    conversations = [];
    currentId = null;
    persist();
    render();
    dialog.close();
  });

  render();
})();
