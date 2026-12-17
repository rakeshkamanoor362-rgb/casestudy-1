


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@SpringBootApplication
public class QuizApp {

    public static void main(String[] args) {
        SpringApplication.run(QuizApp.class, args);
    }

    /* =====================================================================
     *  DOMAIN & DTOs
     * ===================================================================== */

    /** Stored question. The answer is never sent to the browser until checked. */
    public record Question(Long id, String category, String difficulty, String text,
                           List<String> options, int answerIndex, String explanation) {}

    public record QuestionView(Long id, String category, String difficulty, String text,
                               List<String> options) {}

    public record CheckRequest(Long questionId, int selectedIndex) {}

    public record CheckResponse(boolean correct, int correctIndex, String explanation) {}

    /* =====================================================================
     *  QUESTION BANK (add more entries here)
     * ===================================================================== */

    static final List<Question> QUESTIONS = List.of(
        new Question(1L, "Java & Spring", "easy",
            "Which keyword prevents a class from being extended?",
            List.of("static", "final", "abstract", "private"), 1,
            "Marking a class final stops any other class from inheriting from it."),
        new Question(2L, "Java & Spring", "medium",
            "Which collection does not allow duplicate elements?",
            List.of("ArrayList", "LinkedList", "HashSet", "HashMap"), 2,
            "A Set stores unique elements, so HashSet rejects duplicates."),
        new Question(3L, "Java & Spring", "easy",
            "Which annotation marks the entry point of a Spring Boot application?",
            List.of("@Component", "@SpringBootApplication", "@Bean", "@Service"), 1,
            "@SpringBootApplication enables auto-configuration and component scanning."),
        new Question(4L, "Java & Spring", "medium",
            "What does @RestController combine?",
            List.of("@Controller and @ResponseBody", "@Service and @Repository",
                    "@Component and @Bean", "@Controller and @RequestMapping"), 0,
            "@RestController is @Controller plus @ResponseBody on every method."),
        new Question(5L, "Web Development", "easy",
            "Which HTML tag creates the largest heading?",
            List.of("<h6>", "<heading>", "<h1>", "<head>"), 2,
            "<h1> is the highest-level heading; <h6> is the smallest."),
        new Question(6L, "Web Development", "easy",
            "Which CSS property sets the text colour?",
            List.of("font-color", "text-color", "color", "foreground"), 2,
            "The color property controls the foreground colour of text."),
        new Question(7L, "Web Development", "medium",
            "What does the === operator check in JavaScript?",
            List.of("Value only, with type coercion", "Value and type, without coercion",
                    "Reference equality only", "Type only"), 1,
            "Strict equality compares both value and type without coercion."),
        new Question(8L, "Web Development", "easy",
            "Which HTTP method is typically used to create a new resource?",
            List.of("GET", "PUT", "POST", "DELETE"), 2,
            "POST is conventionally used to create a resource on the server."),
        new Question(9L, "General Knowledge", "easy",
            "What is the capital of Australia?",
            List.of("Sydney", "Melbourne", "Canberra", "Perth"), 2,
            "Canberra was purpose-built as a compromise between Sydney and Melbourne."),
        new Question(10L, "General Knowledge", "easy",
            "Which planet is known as the Red Planet?",
            List.of("Venus", "Mars", "Jupiter", "Saturn"), 1,
            "Mars looks red because of iron oxide (rust) on its surface."),
        new Question(11L, "General Knowledge", "medium",
            "What is the chemical symbol for gold?",
            List.of("Ag", "Gd", "Au", "Go"), 2,
            "Au comes from the Latin word aurum.")
    );

    /* =====================================================================
     *  SERVICE
     * ===================================================================== */

    @Service
    public static class QuizService {

        public List<String> categories() {
            return QUESTIONS.stream().map(Question::category).distinct().sorted().toList();
        }

        public List<QuestionView> getQuestions(String category, int count) {
            boolean allTopics = category == null || category.isBlank() || category.equalsIgnoreCase("all");
            List<Question> pool = new ArrayList<>(QUESTIONS.stream()
                    .filter(q -> allTopics || q.category().equalsIgnoreCase(category))
                    .toList());
            Collections.shuffle(pool);
            return pool.stream()
                    .limit(Math.max(1, count))
                    .map(q -> new QuestionView(q.id(), q.category(), q.difficulty(), q.text(), q.options()))
                    .toList();
        }

        public CheckResponse check(CheckRequest req) {
            Question q = QUESTIONS.stream()
                    .filter(x -> x.id().equals(req.questionId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Unknown question id: " + req.questionId()));
            return new CheckResponse(req.selectedIndex() == q.answerIndex(), q.answerIndex(), q.explanation());
        }
    }

    /* =====================================================================
     *  CONTROLLERS
     * ===================================================================== */

    @RestController
    @RequestMapping("/api")
    public static class QuizController {

        private final QuizService quizService;

        public QuizController(QuizService quizService) {
            this.quizService = quizService;
        }

        @GetMapping("/categories")
        public List<String> categories() {
            return quizService.categories();
        }

        @GetMapping("/questions")
        public List<QuestionView> questions(@RequestParam(required = false) String category,
                                            @RequestParam(defaultValue = "10") int count) {
            return quizService.getQuestions(category, Math.min(count, 50));
        }

        @PostMapping("/check")
        public CheckResponse check(@RequestBody CheckRequest request) {
            return quizService.check(request);
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @RestController
    public static class PageController {

        @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
        public String index() {
            return PAGE;
        }
    }

    /* =====================================================================
     *  FRONTEND (HTML + CSS + JS, served from "/")
     * ===================================================================== */

    static final String PAGE = """
<!DOCTYPE html>
<html lang="en" data-theme="light">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="description" content="QuizForge - test your knowledge with timed quizzes." />
  <title>QuizForge - Test your knowledge</title>
  <script>
    (function () {
      var saved = localStorage.getItem('quiz-theme');
      var dark = saved ? saved === 'dark' : window.matchMedia('(prefers-color-scheme: dark)').matches;
      document.documentElement.dataset.theme = dark ? 'dark' : 'light';
    })();
  </script>
  <style>
    :root {
      --bg: #f5f7fb; --surface: #ffffff; --text: #1b2236; --muted: #66708a; --border: #e3e8f2;
      --primary: #5b5bf6; --primary-2: #8b5cf6; --ok: #16a34a; --ok-bg: #e8f9ef;
      --bad: #dc2626; --bad-bg: #fdecec; --shadow: 0 10px 30px rgba(20, 30, 70, 0.08); --radius: 18px;
    }
    [data-theme="dark"] {
      --bg: #0f1224; --surface: #171b33; --text: #e9ecf8; --muted: #9aa3c2; --border: #262c4d;
      --ok-bg: #12301f; --bad-bg: #3a1717; --shadow: 0 10px 30px rgba(0, 0, 0, 0.35);
    }
    *, *::before, *::after { box-sizing: border-box; }
    [hidden] { display: none !important; }
    body {
      margin: 0; min-height: 100vh; color: var(--text); line-height: 1.5;
      font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
      background:
        radial-gradient(1000px 500px at 10% -10%, rgba(139, 92, 246, 0.18), transparent),
        radial-gradient(900px 500px at 110% 0%, rgba(91, 91, 246, 0.16), transparent),
        var(--bg);
      background-attachment: fixed;
    }
    :focus-visible { outline: 3px solid rgba(91, 91, 246, 0.55); outline-offset: 2px; }
    h1 { font-size: clamp(26px, 4vw, 34px); margin: 0 0 6px; letter-spacing: -0.02em; }
    h2.question { font-size: clamp(20px, 3vw, 24px); margin: 14px 0 18px; line-height: 1.35; }
    h3 { font-size: 13px; text-transform: uppercase; letter-spacing: 0.08em; color: var(--muted); margin: 26px 0 10px; }
    .muted { color: var(--muted); }
    .small { font-size: 13px; }
    .center { text-align: center; }
    .hint { font-size: 13px; color: var(--muted); text-align: center; margin: 14px 0 0; }

    .topbar { display: flex; justify-content: space-between; align-items: center; max-width: 820px; margin: 0 auto; padding: 20px 20px 0; }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 18px; }
    .logo {
      display: grid; place-items: center; width: 34px; height: 34px; border-radius: 10px;
      background: linear-gradient(135deg, var(--primary), var(--primary-2)); color: #fff; font-weight: 800;
    }
    .container { max-width: 820px; margin: 0 auto; padding: 20px; }
    .card {
      background: var(--surface); border: 1px solid var(--border); border-radius: var(--radius);
      box-shadow: var(--shadow); padding: 30px; animation: rise 0.35s ease;
    }
    @keyframes rise { from { opacity: 0; transform: translateY(10px); } to { opacity: 1; transform: none; } }

    .btn {
      font: inherit; font-weight: 600; border: 0; border-radius: 12px; padding: 12px 20px; cursor: pointer;
      transition: transform 0.1s, box-shadow 0.2s, opacity 0.2s;
    }
    .btn:active { transform: scale(0.98); }
    .btn:disabled { opacity: 0.6; cursor: not-allowed; }
    .btn.primary { color: #fff; background: linear-gradient(135deg, var(--primary), var(--primary-2)); box-shadow: 0 8px 20px rgba(91, 91, 246, 0.3); }
    .btn.primary:hover { box-shadow: 0 10px 26px rgba(91, 91, 246, 0.42); }
    .btn.ghost { background: transparent; color: var(--muted); border: 1px solid var(--border); }
    .btn.ghost:hover { color: var(--text); border-color: var(--muted); }
    .btn.small { padding: 7px 12px; font-size: 13px; }
    .btn.block { width: 100%; margin-top: 28px; padding: 15px; font-size: 16px; }
    .icon-btn { width: 42px; height: 42px; border-radius: 12px; border: 1px solid var(--border); background: var(--surface); cursor: pointer; font-size: 18px; }

    .chip-group { display: flex; flex-wrap: wrap; gap: 8px; }
    .chip {
      font: inherit; font-size: 14px; color: var(--text); background: transparent;
      border: 1px solid var(--border); border-radius: 999px; padding: 9px 16px; cursor: pointer; transition: all 0.15s;
    }
    .chip:hover { border-color: var(--primary); }
    .chip.active { background: var(--primary); border-color: var(--primary); color: #fff; }

    .quiz-top { display: flex; align-items: center; gap: 12px; }
    .quiz-top .pill { margin-left: auto; }
    .pill { background: var(--border); padding: 6px 12px; border-radius: 999px; font-size: 13px; font-weight: 600; }
    .timer { position: relative; width: 48px; height: 48px; display: grid; place-items: center; }
    .timer span { position: absolute; font-size: 13px; font-weight: 700; font-variant-numeric: tabular-nums; }
    .timer svg, .score svg { position: absolute; inset: 0; width: 100%; height: 100%; transform: rotate(-90deg); }
    .track { fill: none; stroke: var(--border); stroke-width: 4; }
    .ring {
      fill: none; stroke: var(--primary); stroke-width: 4; stroke-linecap: round;
      stroke-dasharray: 125.66; stroke-dashoffset: 0; transition: stroke-dashoffset 0.9s linear, stroke 0.3s;
    }
    .ring.danger { stroke: var(--bad); }
    .progress { height: 8px; background: var(--border); border-radius: 99px; overflow: hidden; margin-top: 18px; }
    #progress-fill { height: 100%; width: 0; background: linear-gradient(90deg, var(--primary), var(--primary-2)); transition: width 0.4s ease; }

    .meta { display: flex; gap: 8px; margin-top: 18px; flex-wrap: wrap; }
    .tag {
      font-size: 12px; font-weight: 700; letter-spacing: 0.04em; text-transform: uppercase;
      padding: 4px 10px; border-radius: 8px; background: rgba(91, 91, 246, 0.12); color: var(--primary);
    }
    .tag.soft { background: var(--border); color: var(--muted); }
    #q-text { animation: rise 0.3s ease; }

    .options { display: grid; gap: 12px; }
    .option {
      display: flex; align-items: center; gap: 14px; width: 100%; font: inherit; font-size: 16px; text-align: left;
      color: var(--text); background: var(--surface); border: 1.5px solid var(--border); border-radius: 14px;
      padding: 14px 16px; cursor: pointer; transition: border-color 0.15s, background 0.15s, transform 0.15s, opacity 0.2s;
    }
    .option:hover:not(:disabled) { border-color: var(--primary); transform: translateX(3px); }
    .option:disabled { cursor: default; }
    .option .key {
      flex: none; display: grid; place-items: center; width: 30px; height: 30px; border-radius: 8px;
      background: var(--border); color: var(--muted); font-size: 13px; font-weight: 700;
    }
    .option.correct { border-color: var(--ok); background: var(--ok-bg); }
    .option.correct .key { background: var(--ok); color: #fff; }
    .option.wrong { border-color: var(--bad); background: var(--bad-bg); }
    .option.wrong .key { background: var(--bad); color: #fff; }
    .option.dim { opacity: 0.5; }

    .feedback { margin-top: 18px; padding: 16px 18px; border-radius: 14px; animation: rise 0.3s ease; }
    .feedback.good { background: var(--ok-bg); }
    .feedback.good strong { color: var(--ok); }
    .feedback.bad { background: var(--bad-bg); }
    .feedback.bad strong { color: var(--bad); }
    .feedback p { margin: 6px 0 0; }

    .actions { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 12px; margin-top: 22px; }
    .center-actions { justify-content: center; }

    #result-screen { text-align: center; }
    .score { position: relative; width: 150px; height: 150px; margin: 8px auto 18px; display: grid; place-items: center; }
    .score .ring { stroke-width: 8; stroke-dasharray: 301.59; transition: stroke-dashoffset 1.2s ease; }
    .score .track { stroke-width: 8; }
    #score-value { font-size: 30px; font-weight: 800; }
    .review { text-align: left; list-style: none; padding: 0; margin: 0; display: grid; gap: 10px; }
    .review li { border: 1px solid var(--border); border-left: 4px solid var(--border); border-radius: 12px; padding: 12px 14px; }
    .review li.ok { border-left-color: var(--ok); }
    .review li.no { border-left-color: var(--bad); }
    .review h4 { margin: 0 0 4px; font-size: 15px; }
    .review p { margin: 0; font-size: 14px; color: var(--muted); }

    .toast {
      position: fixed; left: 50%; bottom: 24px; transform: translate(-50%, 140px); max-width: 90vw;
      padding: 12px 18px; border-radius: 12px; background: var(--text); color: var(--surface);
      font-size: 14px; box-shadow: var(--shadow); transition: transform 0.3s ease;
    }
    .toast.show { transform: translate(-50%, 0); }

    @media (max-width: 560px) {
      .card { padding: 20px; }
      .container { padding: 14px; }
      .option { font-size: 15px; }
      .actions .btn { width: 100%; }
    }
    @media (prefers-reduced-motion: reduce) {
      *, *::before, *::after { animation: none !important; transition: none !important; }
    }
  </style>
</head>
<body>
  <header class="topbar">
    <div class="brand"><span class="logo" aria-hidden="true">Q</span><span>QuizForge</span></div>
    <button id="theme-toggle" class="icon-btn" type="button" aria-label="Toggle dark mode">🌓</button>
  </header>

  <main class="container">

    <section id="start-screen" class="card" aria-labelledby="start-title">
      <h1 id="start-title">Test your knowledge</h1>
      <p class="muted">Pick a topic and length, then answer as fast as you can.</p>

      <h3>Topic</h3>
      <div id="category-list" class="chip-group" role="group" aria-label="Topic">
        <button class="chip active" type="button" data-value="all" aria-pressed="true">All topics</button>
      </div>

      <h3>Questions</h3>
      <div id="count-list" class="chip-group" role="group" aria-label="Number of questions">
        <button class="chip" type="button" data-value="5" aria-pressed="false">5</button>
        <button class="chip active" type="button" data-value="10" aria-pressed="true">10</button>
        <button class="chip" type="button" data-value="15" aria-pressed="false">15</button>
      </div>

      <button id="start-btn" class="btn primary block" type="button">Start quiz</button>
      <p id="best" class="muted small center"></p>
      <p class="hint">Tip: press 1–4 to answer and Enter to continue.</p>
    </section>

    <section id="quiz-screen" class="card" hidden>
      <div class="quiz-top">
        <button id="quit-btn" class="btn ghost small" type="button">Quit</button>
        <span id="score-live" class="pill" aria-live="polite"></span>
        <div class="timer" aria-hidden="true">
          <svg viewBox="0 0 48 48">
            <circle class="track" cx="24" cy="24" r="20"></circle>
            <circle id="timer-ring" class="ring" cx="24" cy="24" r="20"></circle>
          </svg>
          <span id="timer-text"></span>
        </div>
      </div>

      <div class="progress" role="progressbar" aria-label="Quiz progress"><div id="progress-fill"></div></div>
      <p id="progress-text" class="muted small"></p>

      <div class="meta">
        <span id="q-category" class="tag"></span>
        <span id="q-difficulty" class="tag soft"></span>
      </div>

      <h2 id="q-text" class="question" tabindex="-1"></h2>
      <div id="options" class="options"></div>

      <div id="feedback" class="feedback" role="status" hidden>
        <strong id="feedback-title"></strong>
        <p id="feedback-text"></p>
      </div>

      <div class="actions">
        <button id="next-btn" class="btn primary" type="button" hidden>Next question</button>
      </div>
    </section>

    <section id="result-screen" class="card" hidden>
      <div class="score">
        <svg viewBox="0 0 120 120" aria-hidden="true">
          <circle class="track" cx="60" cy="60" r="48"></circle>
          <circle id="score-ring" class="ring" cx="60" cy="60" r="48"></circle>
        </svg>
        <div id="score-value"></div>
      </div>
      <h2 id="result-title"></h2>
      <p id="result-sub" class="muted"></p>

      <h3>Review</h3>
      <ol id="review" class="review"></ol>

      <div class="actions center-actions">
        <button id="retry-btn" class="btn primary" type="button">Play again</button>
        <button id="home-btn" class="btn ghost" type="button">Change topic</button>
      </div>
    </section>
  </main>

  <div id="toast" class="toast" role="status" aria-live="polite"></div>

  <script>
  (() => {
    'use strict';

    const API = '/api';
    const TIME_LIMIT = 20;
    const BEST_KEY = 'quiz-best';
    const THEME_KEY = 'quiz-theme';

    const $ = (sel) => document.querySelector(sel);
    const screens = { start: $('#start-screen'), quiz: $('#quiz-screen'), result: $('#result-screen') };

    const state = {
      category: 'all', count: 10, questions: [], index: 0, score: 0,
      answers: [], locked: false, timeLeft: TIME_LIMIT, timer: null,
    };

    function show(name) {
      Object.entries(screens).forEach(([key, el]) => { el.hidden = key !== name; });
    }

    async function api(path, options = {}) {
      const res = await fetch(API + path, { headers: { 'Content-Type': 'application/json' }, ...options });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.error || `Request failed (${res.status})`);
      return data;
    }

    let toastTimer;
    function toast(message) {
      const el = $('#toast');
      el.textContent = message;
      el.classList.add('show');
      clearTimeout(toastTimer);
      toastTimer = setTimeout(() => el.classList.remove('show'), 3000);
    }

    function loadBest() {
      const best = Number(localStorage.getItem(BEST_KEY) || 0);
      $('#best').textContent = best ? `Your best score so far: ${best}%` : '';
    }

    async function loadCategories() {
      try {
        const categories = await api('/categories');
        const group = $('#category-list');
        categories.forEach((name) => {
          const chip = document.createElement('button');
          chip.className = 'chip';
          chip.type = 'button';
          chip.dataset.value = name;
          chip.textContent = name;
          chip.setAttribute('aria-pressed', 'false');
          group.appendChild(chip);
        });
      } catch (err) {
        toast('Could not reach the server. Is the app running?');
      }
    }

    function bindChipGroup(group, onSelect) {
      group.addEventListener('click', (e) => {
        const chip = e.target.closest('.chip');
        if (!chip) return;
        group.querySelectorAll('.chip').forEach((c) => {
          const active = c === chip;
          c.classList.toggle('active', active);
          c.setAttribute('aria-pressed', String(active));
        });
        onSelect(chip.dataset.value);
      });
    }

    async function startQuiz() {
      const btn = $('#start-btn');
      btn.disabled = true;
      btn.textContent = 'Loading…';
      try {
        const params = new URLSearchParams({ category: state.category, count: state.count });
        state.questions = await api(`/questions?${params}`);
        if (!state.questions.length) throw new Error('No questions available for this topic yet.');
        Object.assign(state, { index: 0, score: 0, answers: [] });
        show('quiz');
        renderQuestion();
      } catch (err) {
        toast(err.message);
      } finally {
        btn.disabled = false;
        btn.textContent = 'Start quiz';
      }
    }

    function renderQuestion() {
      const q = state.questions[state.index];
      const total = state.questions.length;

      state.locked = false;
      $('#progress-fill').style.width = `${(state.index / total) * 100}%`;
      $('#progress-text').textContent = `Question ${state.index + 1} of ${total}`;
      $('#score-live').textContent = `Score ${state.score}`;
      $('#q-category').textContent = q.category;
      $('#q-difficulty').textContent = q.difficulty;

      const heading = $('#q-text');
      heading.textContent = q.text;

      const list = $('#options');
      list.innerHTML = '';
      q.options.forEach((text, i) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'option';
        btn.dataset.index = i;
        btn.setAttribute('aria-label', `Option ${i + 1}: ${text}`);

        const key = document.createElement('span');
        key.className = 'key';
        key.textContent = i + 1;

        const label = document.createElement('span');
        label.textContent = text;

        btn.append(key, label);
        list.appendChild(btn);
      });

      $('#feedback').hidden = true;
      $('#next-btn').hidden = true;
      heading.focus({ preventScroll: true });
      startTimer();
    }

    function startTimer() {
      clearInterval(state.timer);
      state.timeLeft = TIME_LIMIT;
      updateTimer();
      state.timer = setInterval(() => {
        state.timeLeft -= 1;
        updateTimer();
        if (state.timeLeft <= 0) {
          clearInterval(state.timer);
          submitAnswer(-1);
        }
      }, 1000);
    }

    function updateTimer() {
      const ring = $('#timer-ring');
      const circumference = 2 * Math.PI * 20;
      $('#timer-text').textContent = state.timeLeft;
      ring.style.strokeDashoffset = circumference * (1 - state.timeLeft / TIME_LIMIT);
      ring.classList.toggle('danger', state.timeLeft <= 5);
    }

    async function submitAnswer(selectedIndex) {
      if (state.locked) return;
      state.locked = true;
      clearInterval(state.timer);

      const q = state.questions[state.index];
      let res;
      try {
        res = await api('/check', {
          method: 'POST',
          body: JSON.stringify({ questionId: q.id, selectedIndex }),
        });
      } catch (err) {
        toast(err.message);
        state.locked = false;
        startTimer();
        return;
      }

      if (res.correct) state.score += 1;
      state.answers.push({
        question: q, selected: selectedIndex, correctIndex: res.correctIndex,
        correct: res.correct, explanation: res.explanation,
      });

      highlightOptions(selectedIndex, res.correctIndex);
      showFeedback(res, selectedIndex);

      $('#score-live').textContent = `Score ${state.score}`;
      const next = $('#next-btn');
      next.textContent = state.index === state.questions.length - 1 ? 'See results' : 'Next question';
      next.hidden = false;
      next.focus({ preventScroll: true });
    }

    function highlightOptions(selected, correctIndex) {
      document.querySelectorAll('.option').forEach((btn) => {
        const i = Number(btn.dataset.index);
        btn.disabled = true;
        if (i === correctIndex) btn.classList.add('correct');
        else if (i === selected) btn.classList.add('wrong');
        else btn.classList.add('dim');
      });
    }

    function showFeedback(res, selected) {
      const box = $('#feedback');
      box.className = `feedback ${res.correct ? 'good' : 'bad'}`;
      $('#feedback-title').textContent = res.correct ? 'Correct!' : (selected < 0 ? "Time's up" : 'Not quite');
      $('#feedback-text').textContent = res.explanation;
      box.hidden = false;
    }

    function nextQuestion() {
      state.index += 1;
      if (state.index >= state.questions.length) showResults();
      else renderQuestion();
    }

    function showResults() {
      show('result');
      const total = state.questions.length;
      const pct = Math.round((state.score / total) * 100);

      $('#score-ring').style.strokeDashoffset = 301.59 * (1 - pct / 100);
      $('#score-value').textContent = `${pct}%`;
      $('#result-title').textContent = pct >= 80 ? 'Outstanding!' : pct >= 50 ? 'Nice work!' : 'Keep practising!';
      $('#result-sub').textContent = `You got ${state.score} out of ${total} right.`;

      const best = Number(localStorage.getItem(BEST_KEY) || 0);
      if (pct > best) localStorage.setItem(BEST_KEY, String(pct));
      loadBest();

      const review = $('#review');
      review.innerHTML = '';
      state.answers.forEach((a, n) => {
        const li = document.createElement('li');
        li.className = a.correct ? 'ok' : 'no';

        const title = document.createElement('h4');
        title.textContent = `${n + 1}. ${a.question.text}`;

        const detail = document.createElement('p');
        const correctText = a.question.options[a.correctIndex];
        detail.textContent = a.correct
          ? `✓ ${correctText}`
          : `✗ Your answer: ${a.selected < 0 ? 'No answer' : a.question.options[a.selected]} · Correct: ${correctText}`;

        li.append(title, detail);
        review.appendChild(li);
      });
    }

    function toggleTheme() {
      const next = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
      document.documentElement.dataset.theme = next;
      localStorage.setItem(THEME_KEY, next);
    }

    bindChipGroup($('#category-list'), (value) => { state.category = value; });
    bindChipGroup($('#count-list'), (value) => { state.count = Number(value); });

    $('#start-btn').addEventListener('click', startQuiz);
    $('#next-btn').addEventListener('click', nextQuestion);
    $('#retry-btn').addEventListener('click', startQuiz);
    $('#home-btn').addEventListener('click', () => show('start'));
    $('#theme-toggle').addEventListener('click', toggleTheme);

    $('#quit-btn').addEventListener('click', () => {
      if (!confirm('Quit this quiz? Your progress will be lost.')) return;
      clearInterval(state.timer);
      show('start');
    });

    $('#options').addEventListener('click', (e) => {
      const btn = e.target.closest('.option');
      if (btn && !state.locked) submitAnswer(Number(btn.dataset.index));
    });

    document.addEventListener('keydown', (e) => {
      if (screens.quiz.hidden) return;
      if (/^[1-4]$/.test(e.key) && !state.locked) {
        const idx = Number(e.key) - 1;
        if (idx < state.questions[state.index].options.length) submitAnswer(idx);
      }
      if (e.key === 'Enter' && !$('#next-btn').hidden && e.target.tagName !== 'BUTTON') {
        nextQuestion();
      }
    });

    loadBest();
    loadCategories();
  })();
  </script>
</body>
</html>
""";

    /* =====================================================================
     *  ERROR HANDLING
     * ===================================================================== */
    // (Handled in QuizController via @ExceptionHandler above.)
}
