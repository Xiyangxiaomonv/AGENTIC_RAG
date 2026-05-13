import React from 'react';
import { createRoot } from 'react-dom/client';
import './styles.css';

type Citation = {
  source: string;
  content: string;
  score: number;
  sourceType: string;
};

type ChatResponse = {
  userId: string;
  sessionId: string;
  answer: string;
  citations: Citation[];
};

type AgentToolCall = {
  toolName: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  status: string;
  summary: string;
};

type AgentChatResponse = {
  userId: string;
  sessionId: string;
  answer: string;
  intent: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  workflowType: string;
  humanHandoff: boolean;
  promptVersion: string;
  toolCalls: AgentToolCall[];
};

type AgentWorkflowEvent = {
  userId: string;
  sessionId: string;
  intent: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  workflowType: string;
  humanHandoff: boolean;
};

type StreamHandlers<TComplete> = {
  onDelta: (token: string) => void;
  onComplete: (response: TComplete) => void;
  onError: (payload: { code?: string; message?: string }) => void;
  onWorkflow?: (workflow: AgentWorkflowEvent) => void;
  onTool?: (tool: AgentToolCall) => void;
};

type IngestionResponse = {
  source: string;
  chunkCount: number;
  totalChunks: number;
  supportedFormats: string[];
};

type ChatMessage = {
  id: string;
  role: 'user' | 'assistant';
  content: string;
};

const agentQuickPrompts = [
  '预算 300，帮我推荐一款适合通勤降噪的耳机，性价比高一点',
  '帮我查一下订单 OD202605130001 的物流',
  '我要退款并取消订单 OD202605130001',
  '查询一下我的会员信息'
];

const welcomeMessage =
  '你好，我是 NeonMart Agent 客服。你可以直接问商品推荐、订单物流、会员信息、售后政策；涉及退款、改地址、取消订单等高危操作时，我会按流程转人工处理。';

function App() {
  const [message, setMessage] = React.useState('');
  const [messages, setMessages] = React.useState<ChatMessage[]>([
    {
      id: crypto.randomUUID(),
      role: 'assistant',
      content: welcomeMessage
    }
  ]);
  const [citations, setCitations] = React.useState<Citation[]>([]);
  const [agentTrace, setAgentTrace] = React.useState<AgentChatResponse | null>(null);
  const [isLoading, setIsLoading] = React.useState(false);
  const [isUploading, setIsUploading] = React.useState(false);
  const [isImageAsking, setIsImageAsking] = React.useState(false);
  const [attachmentMenuOpen, setAttachmentMenuOpen] = React.useState(false);
  const [uploadFile, setUploadFile] = React.useState<File | null>(null);
  const [imageQuestionFile, setImageQuestionFile] = React.useState<File | null>(null);
  const [uploadResult, setUploadResult] = React.useState<IngestionResponse | null>(null);
  const [error, setError] = React.useState<string | null>(null);
  const sessionId = React.useRef(`web-${Date.now()}`);
  const listRef = React.useRef<HTMLDivElement | null>(null);
  const knowledgeInputRef = React.useRef<HTMLInputElement | null>(null);
  const imageInputRef = React.useRef<HTMLInputElement | null>(null);

  React.useEffect(() => {
    listRef.current?.scrollTo({ top: listRef.current.scrollHeight, behavior: 'smooth' });
  }, [messages, isLoading]);

  async function submit(nextMessage = message) {
    const content = nextMessage.trim();
    if (!content || isLoading || isImageAsking) {
      return;
    }

    if (imageQuestionFile) {
      await askImageQuestion(content);
      return;
    }

    await submitAgent(content);
  }

  async function submitAgent(content: string) {
    const assistantId = crypto.randomUUID();
    setError(null);
    setMessage('');
    setIsLoading(true);
    setCitations([]);
    setAgentTrace(null);
    setMessages((current) => [
      ...current,
      { id: crypto.randomUUID(), role: 'user', content },
      { id: assistantId, role: 'assistant', content: '' }
    ]);

    try {
      const response = await fetch('/api/agent/chat/stream', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          userId: 'demo-user-1',
          sessionId: sessionId.current,
          message: content
        })
      });
      if (!response.ok) {
        throw new Error(`Agent 请求失败：${response.status}`);
      }
      if (!response.body) {
        throw new Error('浏览器没有收到 Agent 流式响应体');
      }

      await readSseStream<AgentChatResponse>(response.body, {
        onDelta: (token) => appendAssistantToken(assistantId, token),
        onWorkflow: (workflow) => {
          setAgentTrace({
            userId: workflow.userId,
            sessionId: workflow.sessionId,
            answer: '',
            intent: workflow.intent,
            riskLevel: workflow.riskLevel,
            workflowType: workflow.workflowType,
            humanHandoff: workflow.humanHandoff,
            promptVersion: 'loading',
            toolCalls: []
          });
        },
        onTool: (tool) => {
          setAgentTrace((current) => current
            ? { ...current, toolCalls: [...current.toolCalls, tool] }
            : {
                userId: 'demo-user-1',
                sessionId: sessionId.current,
                answer: '',
                intent: 'UNKNOWN',
                riskLevel: tool.riskLevel,
                workflowType: 'UNKNOWN',
                humanHandoff: false,
                promptVersion: 'loading',
                toolCalls: [tool]
              });
        },
        onComplete: (data) => {
          setAgentTrace(data);
          if (data.answer && data.answer.trim()) {
            replaceAssistantMessage(assistantId, data.answer);
          }
        },
        onError: (payload) => {
          throw new Error(payload.message || 'Agent 流式响应失败');
        }
      });
    } catch (unknownError) {
      const text = unknownError instanceof Error ? unknownError.message : '未知错误';
      setError(`${text}。请确认 Spring Boot 后端已启动，并且 Vite 代理能访问 8080。`);
      replaceAssistantMessage(assistantId, '抱歉，Agent 服务暂时不可用，请稍后再试。');
    } finally {
      setIsLoading(false);
    }
  }

  function appendAssistantToken(id: string, token: string) {
    setMessages((current) =>
      current.map((item) =>
        item.id === id ? { ...item, content: item.content + token } : item
      )
    );
  }

  function replaceAssistantMessage(id: string, content: string) {
    setMessages((current) =>
      current.map((item) =>
        item.id === id ? { ...item, content } : item
      )
    );
  }

  function resetConversation() {
    sessionId.current = `web-${Date.now()}`;
    setMessages([
      {
        id: crypto.randomUUID(),
        role: 'assistant',
        content: welcomeMessage
      }
    ]);
    setCitations([]);
    setAgentTrace(null);
    setError(null);
  }

  async function uploadKnowledge(file = uploadFile) {
    if (!file || isUploading) {
      return;
    }

    setError(null);
    setIsUploading(true);
    setUploadFile(file);
    try {
      const form = new FormData();
      form.append('file', file);
      const endpoint = file.type.startsWith('image/')
        ? '/api/multimodal/upload'
        : '/api/documents/upload';
      const response = await fetch(endpoint, {
        method: 'POST',
        body: form
      });
      if (!response.ok) {
        throw new Error(`上传失败：${response.status}`);
      }
      const data = (await response.json()) as IngestionResponse;
      setUploadResult(data);
      setMessages((current) => [
        ...current,
        {
          id: crypto.randomUUID(),
          role: 'assistant',
          content: `已上传并解析 ${data.source}，生成 ${data.chunkCount} 个知识切片，后续 Agent 可通过 RAG 工具召回这些内容。`
        }
      ]);
      setUploadFile(null);
      if (knowledgeInputRef.current) {
        knowledgeInputRef.current.value = '';
      }
    } catch (unknownError) {
      const text = unknownError instanceof Error ? unknownError.message : '未知错误';
      setError(`${text}。请确认后端文档/多模态接口可用。`);
    } finally {
      setIsUploading(false);
    }
  }

  async function askImageQuestion(question: string) {
    if (!imageQuestionFile || !question || isImageAsking) {
      return;
    }

    setError(null);
    setMessage('');
    setIsImageAsking(true);
    setIsLoading(true);
    setMessages((current) => [
      ...current,
      {
        id: crypto.randomUUID(),
        role: 'user',
        content: `图片问题：${question}\n附件：${imageQuestionFile.name}`
      }
    ]);

    try {
      const form = new FormData();
      form.append('file', imageQuestionFile);
      form.append('question', question);
      form.append('userId', 'demo-user-1');
      form.append('sessionId', sessionId.current);
      const response = await fetch('/api/multimodal/chat', {
        method: 'POST',
        body: form
      });
      if (!response.ok) {
        throw new Error(`图片问答失败：${response.status}`);
      }
      const data = (await response.json()) as ChatResponse;
      setCitations(data.citations ?? []);
      setMessages((current) => [
        ...current,
        {
          id: crypto.randomUUID(),
          role: 'assistant',
          content: data.answer || '图片已读取，但没有生成有效回答。'
        }
      ]);
      setImageQuestionFile(null);
      if (imageInputRef.current) {
        imageInputRef.current.value = '';
      }
    } catch (unknownError) {
      const text = unknownError instanceof Error ? unknownError.message : '未知错误';
      setError(`${text}。请确认多模态接口可用。`);
    } finally {
      setIsImageAsking(false);
      setIsLoading(false);
    }
  }

  return (
    <main className="app-shell">
      <section className="hero-panel">
        <div className="orb orb-one" />
        <div className="orb orb-two" />
        <div className="brand-row">
          <div className="brand-mark">N</div>
          <div>
            <p className="eyebrow">Agentic RAG Support</p>
            <h1>NeonMart Agent 客服</h1>
          </div>
        </div>
        <p className="hero-copy">
          一个统一的电商客服 Agent 入口，内部按工作流处理商品推荐、订单查询、用户资料、RAG 知识召回和高危转人工。前端不再拆分独立导购模式，所有对话都进入受控 Agent 流程。
        </p>
        <div className="metric-grid">
          <article>
            <strong>Flow</strong>
            <span>固定工作流编排</span>
          </article>
          <article>
            <strong>Tools</strong>
            <span>RAG / 商品 / 订单 / 用户 / 人工</span>
          </article>
          <article>
            <strong>Risk</strong>
            <span>高危操作自动转人工</span>
          </article>
        </div>
        <div className="prompt-stack">
          {agentQuickPrompts.map((prompt) => (
            <button
              className="prompt-chip"
              key={prompt}
              type="button"
              onClick={() => submit(prompt)}
            >
              {prompt}
            </button>
          ))}
        </div>
        <div className="system-card">
          <span className="pulse" />
          <div>
            <strong>API</strong>
            <p>POST /api/agent/chat/stream</p>
          </div>
        </div>
      </section>

      <section className="chat-panel">
        <header className="chat-header">
          <div>
            <p className="eyebrow">Live Agent</p>
            <h2>Agent 对话与工具轨迹</h2>
          </div>
          <button className="ghost-button" type="button" onClick={resetConversation}>
            重新开始
          </button>
        </header>

        <div className="message-list" ref={listRef}>
          {messages.map((item) => (
            <article className={`message ${item.role}`} key={item.id}>
              <div className="avatar">{item.role === 'assistant' ? 'AI' : '你'}</div>
              <div className="bubble">{renderText(item.content)}</div>
            </article>
          ))}
          {isLoading && (
            <article className="message assistant">
              <div className="avatar">AI</div>
              <div className="bubble typing">
                <span />
                <span />
                <span />
              </div>
            </article>
          )}
        </div>

        {error && <div className="error-banner">{error}</div>}

        <CitationShelf citations={citations} />
        <AgentTracePanel trace={agentTrace} />

        <form
          className="composer"
          onSubmit={(event) => {
            event.preventDefault();
            submit();
          }}
        >
          <div className="attachment-zone">
            <button
              className="attach-button"
              type="button"
              aria-label="添加附件"
              onClick={() => setAttachmentMenuOpen((open) => !open)}
            >
              +
            </button>
            {attachmentMenuOpen && (
              <div className="attachment-menu">
                <button
                  type="button"
                  onClick={() => {
                    setAttachmentMenuOpen(false);
                    knowledgeInputRef.current?.click();
                  }}
                >
                  <strong>上传知识文件</strong>
                  <span>PDF、DOCX、TXT、Markdown、图片等，解析后进入 RAG 知识库</span>
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setAttachmentMenuOpen(false);
                    imageInputRef.current?.click();
                  }}
                >
                  <strong>图片问答</strong>
                  <span>选择图片后，在输入框里描述你想问的问题</span>
                </button>
              </div>
            )}
            <input
              ref={knowledgeInputRef}
              className="hidden-file-input"
              type="file"
              accept=".pdf,.docx,.txt,.md,.html,.xml,.csv,.png,.jpg,.jpeg,.bmp,.gif,.webp"
              onChange={(event) => {
                const file = event.target.files?.[0] ?? null;
                if (file) {
                  uploadKnowledge(file);
                }
              }}
            />
            <input
              ref={imageInputRef}
              className="hidden-file-input"
              type="file"
              accept=".png,.jpg,.jpeg,.bmp,.gif,.webp,image/*"
              onChange={(event) => {
                const file = event.target.files?.[0] ?? null;
                setImageQuestionFile(file);
              }}
            />
          </div>
          <div className="composer-input-wrap">
            {(imageQuestionFile || uploadFile || uploadResult) && (
              <div className="attachment-pills">
                {imageQuestionFile && (
                  <span className="attachment-pill">
                    图片：{imageQuestionFile.name}
                    <button
                      type="button"
                      aria-label="移除图片"
                      onClick={() => setImageQuestionFile(null)}
                    >
                      ×
                    </button>
                  </span>
                )}
                {uploadFile && isUploading && (
                  <span className="attachment-pill">正在上传：{uploadFile.name}</span>
                )}
                {uploadResult && !isUploading && (
                  <span className="attachment-pill success">
                    已入库：{uploadResult.source}，{uploadResult.chunkCount} 个切片
                  </span>
                )}
              </div>
            )}
            <textarea
              rows={1}
              value={message}
              placeholder={imageQuestionFile
                ? '请输入你想问图片的问题，例如：这张图里的商品有什么特点？'
                : '例如：预算 300 推荐通勤耳机，或者查订单 OD202605130001 的物流'}
              onChange={(event) => setMessage(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.shiftKey) {
                  event.preventDefault();
                  submit();
                }
              }}
            />
          </div>
          <button type="submit" disabled={isLoading || isImageAsking || isUploading || !message.trim()}>
            <span>{isLoading || isImageAsking ? '处理中' : '发送'}</span>
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M3 11.2 20.4 3.5c.7-.3 1.4.4 1.1 1.1l-7.7 17.4c-.3.8-1.5.7-1.7-.1l-1.5-7.1-7.1-1.5c-.8-.2-.9-1.4-.1-1.7Z" />
            </svg>
          </button>
        </form>
      </section>
    </main>
  );
}

async function readSseStream<TComplete>(
  body: ReadableStream<Uint8Array>,
  handlers: StreamHandlers<TComplete>
) {
  const reader = body.getReader();
  const decoder = new TextDecoder('utf-8');
  let buffer = '';

  while (true) {
    const { value, done } = await reader.read();
    if (done) {
      break;
    }
    buffer += decoder.decode(value, { stream: true });
    const parts = buffer.split(/\r?\n\r?\n/);
    buffer = parts.pop() ?? '';
    for (const part of parts) {
      handleSseEvent(part, handlers);
    }
  }

  if (buffer.trim()) {
    handleSseEvent(buffer, handlers);
  }
}

function handleSseEvent<TComplete>(
  raw: string,
  handlers: StreamHandlers<TComplete>
) {
  let event = 'message';
  const dataLines: string[] = [];

  for (const line of raw.split(/\r?\n/)) {
    if (line.startsWith('event:')) {
      event = line.slice('event:'.length).trim();
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice('data:'.length).trimStart());
    }
  }

  const data = dataLines.join('\n');
  if (!data) {
    return;
  }

  if (event === 'delta') {
    handlers.onDelta(data);
    return;
  }
  if (event === 'heartbeat') {
    return;
  }
  if (event === 'workflow') {
    handlers.onWorkflow?.(JSON.parse(data) as AgentWorkflowEvent);
    return;
  }
  if (event === 'tool') {
    handlers.onTool?.(JSON.parse(data) as AgentToolCall);
    return;
  }
  if (event === 'complete') {
    handlers.onComplete(JSON.parse(data) as TComplete);
    return;
  }
  if (event === 'error') {
    handlers.onError(JSON.parse(data) as { code?: string; message?: string });
  }
}

function CitationShelf({ citations }: { citations: Citation[] }) {
  if (citations.length === 0) {
    return null;
  }

  return (
    <section className="citation-shelf">
      <div className="shelf-header">
        <span>引用来源</span>
        <small>RAG sources</small>
      </div>
      <div className="citation-list">
        {citations.map((citation) => (
          <article className="citation-card" key={`${citation.source}-${citation.score}`}>
            <div>
              <strong>{citation.sourceType || 'source'}</strong>
              <span>{citation.source}</span>
            </div>
            <p>{citation.content}</p>
            <small>score {citation.score.toFixed(3)}</small>
          </article>
        ))}
      </div>
    </section>
  );
}

function AgentTracePanel({ trace }: { trace: AgentChatResponse | null }) {
  if (!trace) {
    return null;
  }

  return (
    <section className="agent-trace">
      <div className="shelf-header">
        <span>Agent 执行轨迹</span>
        <small>prompt {trace.promptVersion}</small>
      </div>
      <div className="agent-status-grid">
        <article>
          <span>Intent</span>
          <strong>{trace.intent}</strong>
        </article>
        <article>
          <span>Risk</span>
          <strong className={`risk-${trace.riskLevel.toLowerCase()}`}>{trace.riskLevel}</strong>
        </article>
        <article>
          <span>Workflow</span>
          <strong>{trace.workflowType}</strong>
        </article>
        <article>
          <span>Handoff</span>
          <strong>{trace.humanHandoff ? 'YES' : 'NO'}</strong>
        </article>
      </div>
      <div className="tool-call-list">
        {trace.toolCalls.map((tool, index) => (
          <article className="tool-call-card" key={`${tool.toolName}-${index}`}>
            <div>
              <strong>{tool.toolName}</strong>
              <span className={`risk-pill risk-${tool.riskLevel.toLowerCase()}`}>{tool.riskLevel}</span>
              <span>{tool.status}</span>
            </div>
            <p>{tool.summary}</p>
          </article>
        ))}
      </div>
    </section>
  );
}

function renderText(text: string) {
  return text.split('\n').map((line, index) => (
    <p key={`${line}-${index}`}>{line || '\u00A0'}</p>
  ));
}

createRoot(document.getElementById('root')!).render(<App />);
