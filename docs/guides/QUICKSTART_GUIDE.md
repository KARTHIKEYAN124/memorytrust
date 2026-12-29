# MemoryTrust 5-Minute Quickstart Guide

Get your LLM agent using MemoryTrust memory in 5 minutes.

## Prerequisites

- MemoryTrust account (sign up at https://memorytrust.io)
- API token (from admin dashboard)
- Python 3.8+ or Node.js 16+

## Step 1: Install Client Library (1 min)

### Python
```bash
pip install memorytrust
```

### JavaScript/TypeScript
```bash
npm install @memorytrust/sdk
```

## Step 2: Initialize Client (1 min)

### Python
```python
from memorytrust import MemoryTrustClient

client = MemoryTrustClient(
    api_token="your-api-token-here",
    agent_id="your-agent-id"
)
```

### JavaScript
```typescript
import { MemoryTrustClient } from '@memorytrust/sdk';

const client = new MemoryTrustClient({
    apiToken: 'your-api-token-here',
    agentId: 'your-agent-id'
});
```

## Step 3: Store a Memory (1 min)

### Python
```python
# Store what your agent learned
memory = await client.memories.create(
    content="The user prefers responses in bullet points",
    source_type="INFERENCE",  # How you learned this
    confidence=0.95,  # How sure you are (0-1)
    tags=["user_preference"]
)
print(f"Stored memory: {memory.id}")
```

### JavaScript
```typescript
const memory = await client.memories.create({
    content: "The user prefers responses in bullet points",
    sourceType: "INFERENCE",
    confidence: 0.95,
    tags: ["user_preference"]
});
console.log(`Stored memory: ${memory.id}`);
```

## Step 4: Retrieve Memory (1 min)

### Python
```python
# Search for relevant memories
results = await client.memories.search(
    query="user preferences",
    limit=5
)

for memory in results:
    print(f"- {memory.content} (confidence: {memory.confidence})")
```

### JavaScript
```typescript
const results = await client.memories.search({
    query: "user preferences",
    limit: 5
});

results.forEach(memory => {
    console.log(`- ${memory.content} (confidence: ${memory.confidence})`);
});
```

## Step 5: Use Memory in Your Agent (1 min)

### Python
```python
def generate_response(user_message: str) -> str:
    # 1. Retrieve relevant memories
    memories = await client.memories.search(
        query=user_message,
        limit=3
    )
    
    # 2. Build context from memories
    context = "\n".join([
        f"- {m.content}"
        for m in memories
        if m.status == "ACTIVE"  # Only use valid memories
    ])
    
    # 3. Augment prompt
    prompt = f"""You are a helpful assistant.
Previous learnings about the user:
{context}

User: {user_message}"""
    
    # 4. Generate response (using your LLM)
    response = your_llm.generate(prompt)
    
    # 5. Store new learning (optional)
    if should_store_learning(response):
        await client.memories.create(
            content=extract_learning(response),
            source_type="INFERENCE",
            confidence=0.9
        )
    
    return response
```

### JavaScript
```typescript
async function generateResponse(userMessage: string): Promise<string> {
    // 1. Retrieve relevant memories
    const memories = await client.memories.search({
        query: userMessage,
        limit: 3
    });
    
    // 2. Build context
    const context = memories
        .filter(m => m.status === "ACTIVE")
        .map(m => `- ${m.content}`)
        .join('\n');
    
    // 3. Augment prompt
    const prompt = `You are a helpful assistant.
Previous learnings about the user:
${context}

User: ${userMessage}`;
    
    // 4. Generate response
    const response = await yourLLM.generate(prompt);
    
    // 5. Store new learning
    if (shouldStoreLearning(response)) {
        await client.memories.create({
            content: extractLearning(response),
            sourceType: "INFERENCE",
            confidence: 0.9
        });
    }
    
    return response;
}
```

## Common Patterns

### Pattern: User Context Memory
```python
# Store facts about the user
await client.memories.create(
    content="User is a Python developer interested in ML",
    tags=["user_profile"],
    confidence=0.95
)
```

### Pattern: Temporal Memory
```python
# Memory valid only during business hours
from datetime import datetime, timedelta

await client.memories.create(
    content="It's currently business hours (9 AM - 5 PM)",
    valid_from=datetime.now(),
    valid_until=datetime.now() + timedelta(hours=8),
    tags=["temporal"]
)
```

### Pattern: Contradictions
```python
# Handle contradictions gracefully
try:
    memory = await client.memories.create(
        content="The user said they prefer Python"
    )
except ContradictionDetectedError as e:
    # Another memory contradicts this
    contradictions = await client.memories.get_contradictions(
        memory_id=e.memory_id
    )
    # Handle or log the contradiction
    logger.info(f"Contradiction detected: {contradictions}")
```

### Pattern: Memory Repair
```python
# Manually trigger repair if needed
repair_result = await client.memories.repair(memory_id)
if repair_result.status == "REPAIR_COMPLETED":
    print(f"Repair successful, confidence: {repair_result.confidence}")
else:
    print("Repair failed, manual review recommended")
```

## Pricing Tiers

| Feature | Starter | Professional | Enterprise |
|---------|---------|-------------|------------|
| Monthly cost | $29 | $99 | Custom |
| Memories/month | 100K | 1M | Unlimited |
| Search queries | 10K | 100K | Unlimited |
| Storage | 10 GB | 100 GB | Custom |
| Support | Email | Priority | 24/7 Phone |
| SLA | 99% | 99.95% | 99.99% |

## Troubleshooting

### "Invalid API token"
- Regenerate token in admin dashboard
- Ensure token has not expired
- Check token is in Authorization header

### "Rate limit exceeded"
- Wait before retrying (backoff: 60 seconds)
- Upgrade to higher tier
- Contact support for enterprise limits

### "Memory not found"
- Check memory ID is correct
- Verify memory hasn't been deleted
- Ensure tenant/agent permissions

### "Contradiction detected"
- Review contradicting memory
- Decide on resolution strategy
- Use `repair()` or manual updates

## Next Steps

1. **Read API Documentation:** https://docs.memorytrust.io/api
2. **Explore Examples:** https://github.com/memorytrust/examples
3. **Join Community:** https://discord.gg/memorytrust
4. **Contact Support:** support@memorytrust.io

## API Reference Quick Link

| Operation | Python | JavaScript |
|-----------|--------|-----------|
| Create memory | `client.memories.create()` | `client.memories.create()` |
| Search memories | `client.memories.search()` | `client.memories.search()` |
| Get memory | `client.memories.get()` | `client.memories.get()` |
| Update memory | `client.memories.update()` | `client.memories.update()` |
| Delete memory | `client.memories.delete()` | `client.memories.delete()` |
| Get contradictions | `client.memories.get_contradictions()` | `client.memories.getContradictions()` |
| Repair memory | `client.memories.repair()` | `client.memories.repair()` |

---

**Happy memory management! Questions? Reach out on Discord or email support@memorytrust.io**
