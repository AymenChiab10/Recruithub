import ReactMarkdown from "react-markdown";

function safeHref(value: string | undefined) {
  if (!value) return undefined;
  const href = value.trim();
  if (/^(https?:|mailto:)/i.test(href) || (href.startsWith("/") && !href.startsWith("//")) || href.startsWith("#")) return href;
  return undefined;
}

export function SafeMarkdown({ content }: { content: string }) {
  return <div className="markdown-body"><ReactMarkdown skipHtml components={{
    a: ({ href, children }) => {
      const safe = safeHref(href);
      return safe ? <a href={safe} rel="noopener noreferrer nofollow" target="_blank">{children}</a> : <span>{children}</span>;
    },
    img: () => null,
  }}>{content}</ReactMarkdown></div>;
}

