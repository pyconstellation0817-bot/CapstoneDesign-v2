const express = require("express");
const axios = require("axios");
const bodyParser = require("body-parser");
const cors = require("cors");
const OpenAI = require("openai");

const app = express();
app.use(cors());
app.use(bodyParser.json());

const openai = new OpenAI({ apiKey: "OPENAI_API_KEY" });
const CLAUDE_KEY = "CLAUDE_API_KEY";

let projectContext = "";

app.post("/load-project", (req, res) => {
  projectContext = req.body.context;
  res.send("Project context loaded");
});

async function askClaude(instruction, code) {
  const prompt = `
You are a senior Android architect.

<ProjectContext>
${projectContext}
</ProjectContext>

Explain how to modify this code.

Instruction: ${instruction}

<TargetCode>
${code}
</TargetCode>
`;

  const response = await axios.post(
    "https://api.anthropic.com/v1/messages",
    {
      model: "claude-3-5-sonnet",
      max_tokens: 1500,
      messages: [{ role: "user", content: prompt }]
    },
    {
      headers: {
        "x-api-key": CLAUDE_KEY,
        "anthropic-version": "2023-06-01",
        "content-type": "application/json"
      }
    }
  );

  return response.data.content[0].text;
}

async function askCodex(explanation, code) {
  const prompt = `
Modify this Android code.

Explanation:
${explanation}

Code:
${code}

Return ONLY fixed code.
`;

  const response = await openai.chat.completions.create({
    model: "gpt-4o-mini-coder",
    messages: [{ role: "user", content: prompt }],
    temperature: 0
  });

  return response.choices[0].message.content;
}

app.post("/fix-code", async (req, res) => {
  const { instruction, code } = req.body;

  try {
    const explanation = await askClaude(instruction, code);
    const fixedCode = await askCodex(explanation, code);
    res.json({ fixedCode });
  } catch (e) {
    res.status(500).send(e.toString());
  }
});

app.listen(3000, () => {
  console.log("AI Router running on http://localhost:3000");
});