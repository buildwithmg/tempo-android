package app.tempo.tracker;

import static app.tempo.tracker.TempoData.*;

import java.util.*;
import org.json.*;

/**
 * The habit library: research-backed programs that run for 90 days in stages. Each stage is a
 * daily routine; once it has been completed on enough days, the next, slightly harder stage
 * unlocks automatically the following morning (start small, then grow).
 */
final class Library {
  static final class Step {
    final String key, name, mode, unit;
    final int goal, sets, rest;
    String[] moves;

    Step(String key, String name, String mode, String unit, int goal, int sets, int rest) {
      this.key = key;
      this.name = name;
      this.mode = mode;
      this.unit = unit;
      this.goal = goal;
      this.sets = sets;
      this.rest = rest;
    }
  }

  static final class Stage {
    final String name, tip;
    final int days;
    final Step[] steps;

    Stage(String name, int days, String tip, Step... steps) {
      this.name = name;
      this.days = days;
      this.tip = tip;
      this.steps = steps;
    }
  }

  static final class Program {
    final String id, name, cat, emoji, blurb, why, source;
    final int color;
    final Stage[] stages;

    Program(
        String id, String name, String cat, String emoji, int color, String blurb, String why,
        String source, Stage... stages) {
      this.id = id;
      this.name = name;
      this.cat = cat;
      this.emoji = emoji;
      this.color = color;
      this.blurb = blurb;
      this.why = why;
      this.source = source;
      this.stages = stages;
    }

    int days() {
      int n = 0;
      for (Stage s : stages) n += s.days;
      return n;
    }

    /** Category used for the activities this program creates. */
    String itemCat() {
      switch (cat) {
        case "fitness":
          return "fitness";
        case "sleep":
        case "health":
          return "health";
        case "learn":
        case "focus":
          return "reading";
        default:
          return "habit";
      }
    }
  }

  static final String[][] CATS = {
    {"all", "All"}, {"fitness", "Fitness"}, {"mind", "Mind"}, {"sleep", "Sleep"},
    {"health", "Health"}, {"learn", "Learning"}, {"focus", "Focus"}, {"social", "Connection"}
  };

  // ---------------------------------------------------------------- step helpers

  static Step reps(String key, String name, int goal) {
    return new Step(key, name, "reps", "reps", goal, 1, 0);
  }

  static Step hold(String key, String name, int sec, int sets) {
    return new Step(key, name, "timed", "sec", sec, sets, sets > 1 ? 20 : 0);
  }

  static Step circuit(String key, String name, int sec, int rest, String... moves) {
    Step s = new Step(key, name, "timed", "sec", sec, moves.length, rest);
    s.moves = moves;
    return s;
  }

  static Step check(String key, String name) {
    return new Step(key, name, "check", "check-in", 1, 1, 0);
  }

  static Step count(String key, String name, String unit, int goal) {
    return new Step(key, name, "number", unit, goal, 1, 0);
  }

  static Step mins(String key, String name, int goal) {
    return new Step(key, name, "time", "min", goal, 1, 0);
  }

  static final String[] SEVEN = {
    "Jumping jacks", "Wall sit", "Push-ups", "Crunches", "Step-ups", "Squats",
    "Triceps dips", "Plank", "High knees", "Lunges", "Push-up & rotate", "Side plank"
  };

  static String[] first(int n) {
    return Arrays.copyOf(SEVEN, n);
  }

  static String[] twice() {
    String[] out = new String[24];
    for (int i = 0; i < 24; i++) out[i] = SEVEN[i % 12];
    return out;
  }

  static final Program[] PROGRAMS = {
    new Program(
        "home_strength", "Home strength", "fitness", "💪", 0xff3f9a4e,
        "Bodyweight strength from zero. No equipment, about 10 minutes.",
        "Strength work at least twice a week builds muscle and protects joints and bones, and a"
            + " short daily routine makes it automatic. Adding a little only once a level feels easy (progressive overload) is how"
            + " strength keeps growing without injury.",
        "WHO physical activity guidelines (2020) · ACSM progression model (2009)",
        new Stage("Foundations", 14, "Knee push-ups are perfect. Form first, speed later.",
            reps("squat", "Squats", 10), reps("push", "Push-ups (knees ok)", 8),
            reps("bridge", "Glute bridges", 12), hold("plank", "Plank hold", 20, 2)),
        new Stage("Builder", 21, "Slow down the lowering part of each rep.",
            reps("squat", "Squats", 15), reps("push", "Push-ups", 10),
            reps("lunge", "Reverse lunges", 10), reps("bridge", "Glute bridges", 15),
            hold("plank", "Plank hold", 30, 3)),
        new Stage("Full body", 25, "Breathe out as you push, in as you lower.",
            reps("squat", "Squats", 20), reps("push", "Push-ups", 15),
            reps("lunge", "Reverse lunges", 16), reps("superman", "Supermans", 12),
            hold("plank", "Plank hold", 45, 3)),
        new Stage("Strength ladder", 30, "You're strong now. Keep every rep clean.",
            reps("squat", "Squats", 30), reps("push", "Push-ups", 25),
            reps("lunge", "Reverse lunges", 20), reps("burpee", "Burpees", 10),
            hold("plank", "Plank hold", 60, 3))),
    new Program(
        "seven_minute", "7-minute workout", "fitness", "⚡", 0xfff08a24,
        "The classic high-intensity circuit. Twelve moves, 30 seconds each.",
        "Short circuits of bodyweight moves done at real effort, with brief rests, improve"
            + " fitness in very little time. The timer names each move for you.",
        "Klika & Jordan, ACSM's Health & Fitness Journal (2013)",
        new Stage("Half circuit", 14, "Six moves. Go at a pace you can keep.",
            circuit("circuit", "Circuit", 30, 15, first(6))),
        new Stage("Full circuit", 21, "All twelve moves with short rests.",
            circuit("circuit", "Circuit", 30, 10, SEVEN)),
        new Stage("Longer efforts", 25, "Forty seconds per move.",
            circuit("circuit", "Circuit", 40, 10, SEVEN)),
        new Stage("Double circuit", 30, "Two full rounds back to back.",
            circuit("circuit", "Circuit", 30, 10, twice()))),
    new Program(
        "mobility", "Mobility & posture", "fitness", "🤸", 0xff2f9e8f,
        "Undo hours of sitting with gentle daily stretches.",
        "Regular stretching increases range of motion within weeks, and short movement breaks"
            + " ease the neck and back stiffness that comes from long hours at a desk.",
        "Thomas et al., Int J Sports Med (2018)",
        new Stage("Loosen up", 14, "Move slowly and never stretch into pain.",
            reps("chin", "Chin tucks", 10), reps("catcow", "Cat-cow", 10),
            hold("hipflexor", "Hip flexor stretch", 30, 2)),
        new Stage("Open the hips", 21, "Breathe out to sink deeper.",
            reps("catcow", "Cat-cow", 10), hold("hipflexor", "Hip flexor stretch", 30, 2),
            hold("hamstring", "Hamstring stretch", 30, 2), reps("rotation", "Thoracic rotations", 10)),
        new Stage("Flow", 25, "Link the moves together smoothly.",
            reps("greatest", "World's greatest stretch", 6), hold("squathold", "Deep squat hold", 30, 2),
            hold("hamstring", "Hamstring stretch", 45, 2), reps("rotation", "Thoracic rotations", 12)),
        new Stage("Full mobility", 30, "Longer holds for lasting range.",
            reps("greatest", "World's greatest stretch", 8), hold("squathold", "Deep squat hold", 60, 2),
            hold("pigeon", "Pigeon stretch", 45, 2), reps("wallangel", "Wall angels", 12),
            reps("chin", "Chin tucks", 15))),
    new Program(
        "walk", "Walk more", "fitness", "🚶", 0xff5a8fd8,
        "Build up to 8,000 steps a day, one small increase at a time.",
        "Every extra 1,000 daily steps lowers the risk of early death. Benefits level off around"
            + " 6,000–8,000 steps for adults over 60 and 8,000–10,000 for younger adults.",
        "Paluch et al., Lancet Public Health (2022)",
        new Stage("First steps", 14, "A short walk after a meal is an easy start.",
            count("steps", "Daily steps", "steps", 4000)),
        new Stage("Daily walker", 21, "Take the stairs whenever you can.",
            count("steps", "Daily steps", "steps", 6000), check("stairs", "Take the stairs")),
        new Stage("Strider", 25, "Brisk means you can talk but not sing.",
            count("steps", "Daily steps", "steps", 7000), mins("brisk", "Brisk walk", 10)),
        new Stage("8K club", 30, "Walking meetings and phone calls count too.",
            count("steps", "Daily steps", "steps", 8000), mins("brisk", "Brisk walk", 20))),
    new Program(
        "mindful", "Mindfulness", "mind", "🧘", 0xff8a6fd1,
        "From three calm minutes to a steady 20-minute practice.",
        "Mindfulness-based programs reliably reduce stress, anxiety and low mood in healthy"
            + " adults. Starting with a few minutes makes the habit easy to keep.",
        "Khoury et al., J Psychosomatic Research (2015)",
        new Stage("Breathing space", 14, "Notice the breath. When the mind wanders, come back.",
            hold("sit", "Meditation", 180, 1)),
        new Stage("Ten quiet minutes", 21, "Pick one everyday activity and do it with full attention.",
            hold("sit", "Meditation", 600, 1), check("mindfulact", "One mindful activity")),
        new Stage("Body scan", 25, "Scan slowly from head to toe.",
            hold("sit", "Meditation or body scan", 900, 1), check("mindfulact", "One mindful activity")),
        new Stage("Steady practice", 30, "This is your practice now.",
            hold("sit", "Meditation", 1200, 1), mins("mindwalk", "Mindful walk", 10))),
    new Program(
        "breathe", "Calm breathing", "mind", "🌬️", 0xff3fa7c9,
        "Five minutes of slow breathing that settles your nervous system.",
        "In a month-long trial, five minutes a day of cyclic sighing (two inhales through the"
            + " nose, one long exhale through the mouth) improved mood and lowered breathing rate"
            + " more than mindfulness meditation.",
        "Balban et al., Cell Reports Medicine (2023)",
        new Stage("Two-minute sigh", 14, "Inhale, top up with a second inhale, then a long exhale.",
            hold("sigh", "Cyclic sighing", 120, 1)),
        new Stage("Five-minute sigh", 21, "Same rhythm, a little longer.",
            hold("sigh", "Cyclic sighing", 300, 1)),
        new Stage("Evening calm", 25, "Box breathing: in 4, hold 4, out 4, hold 4.",
            hold("sigh", "Cyclic sighing", 300, 1), hold("box", "Box breathing at night", 240, 1)),
        new Stage("Calm on demand", 30, "Use a breathing break whenever stress spikes.",
            hold("sigh", "Cyclic sighing", 300, 1), hold("box", "Box breathing at night", 240, 1),
            check("pause", "One breathing break in a busy moment"))),
    new Program(
        "gratitude", "Gratitude & kindness", "mind", "🙏", 0xffe0739a,
        "Train your attention toward what's going well, then share it.",
        "Writing down three good things each evening raised happiness and lowered depressive"
            + " symptoms for six months, and regular acts of kindness boost well-being.",
        "Seligman et al., American Psychologist (2005) · Lyubomirsky et al. (2005)",
        new Stage("Three good things", 14, "Write three things that went well and why.",
            check("three", "Write three good things")),
        new Stage("Savoring", 21, "Pause on one good moment for 20 seconds.",
            check("three", "Write three good things"), check("savor", "Savor one moment")),
        new Stage("Kindness", 25, "Small counts: hold a door, send a kind word.",
            check("three", "Write three good things"), check("kind", "One act of kindness")),
        new Stage("Gratitude out loud", 30, "Tell someone what they mean to you.",
            check("three", "Write three good things"), check("kind", "One act of kindness"),
            check("thank", "Thank someone personally"))),
    new Program(
        "journal", "Journaling", "mind", "✍️", 0xffb07a4a,
        "Clear your head on paper, from three lines to 15 minutes.",
        "Expressive writing about thoughts and feelings is linked to better mood, fewer doctor"
            + " visits and clearer thinking.",
        "Pennebaker, Psychological Science (1997)",
        new Stage("Three lines", 14, "Just three lines. Anything counts.",
            check("lines", "Write three lines")),
        new Stage("Five minutes", 21, "Write without stopping or editing.",
            mins("write", "Journal", 5)),
        new Stage("Ten minutes", 25, "Write about what's on your mind and how it feels.",
            mins("write", "Journal", 10)),
        new Stage("Deep writing", 30, "End each entry with one thing you'll do next.",
            mins("write", "Journal", 15))),
    new Program(
        "sleep", "Sleep reset", "sleep", "😴", 0xff4b5fb8,
        "Better sleep through rhythm, light and a calm wind-down.",
        "Regular sleep timing predicts lower mortality risk even beyond how long you sleep, and"
            + " morning daylight helps set your body clock. These are core parts of CBT for insomnia.",
        "Windred et al., Sleep (2024) · AASM sleep hygiene guidance",
        new Stage("Anchor your wake time", 14, "Same wake-up time every day, weekends too.",
            check("wake", "Wake at my set time"), mins("light", "Morning daylight", 5)),
        new Stage("Wind down", 21, "Dim the lights an hour before bed.",
            check("wake", "Wake at my set time"), mins("light", "Morning daylight", 10),
            check("screens", "Screens off 30 min before bed")),
        new Stage("Caffeine curfew", 25, "Caffeine lingers for hours. Stop early.",
            check("wake", "Wake at my set time"), mins("light", "Morning daylight", 10),
            check("screens", "Screens off 30 min before bed"), check("caffeine", "No caffeine after 2 pm")),
        new Stage("Sleep sanctuary", 30, "Keep the bedroom cool, dark and phone-free.",
            check("wake", "Wake at my set time"), mins("light", "Morning daylight", 15),
            check("screens", "Screens off 30 min before bed"), check("caffeine", "No caffeine after 2 pm"),
            check("phoneout", "Phone charges outside the bedroom"))),
    new Program(
        "rainbow", "Eat the rainbow", "health", "🥗", 0xff6bb33f,
        "Work up to five servings of fruit and vegetables a day.",
        "About five servings a day (two fruit and three vegetables) was linked with the lowest"
            + " risk of death in data from nearly two million people.",
        "Wang et al., Circulation (2021)",
        new Stage("Add one", 14, "Add a fruit or vegetable to a meal you already eat.",
            count("veg", "Fruit & veg servings", "servings", 2), count("water", "Water", "glasses", 6)),
        new Stage("Three a day", 21, "A serving is about a handful.",
            count("veg", "Fruit & veg servings", "servings", 3), count("water", "Water", "glasses", 6),
            check("protein", "Protein at breakfast")),
        new Stage("Four a day", 25, "Try one new colour this week.",
            count("veg", "Fruit & veg servings", "servings", 4), count("water", "Water", "glasses", 8),
            check("protein", "Protein at breakfast")),
        new Stage("Five a day", 30, "Two fruit, three veg. You've got this.",
            count("veg", "Fruit & veg servings", "servings", 5), count("water", "Water", "glasses", 8),
            check("protein", "Protein at breakfast"), check("cook", "Cook one meal at home"))),
    new Program(
        "digital", "Digital balance", "health", "📵", 0xff7d8590,
        "Take back your attention from the phone, one boundary at a time.",
        "Limiting social media to about 30 minutes a day for three weeks led to significant"
            + " drops in loneliness and depression.",
        "Hunt et al., J Social & Clinical Psychology (2018)",
        new Stage("Phone-free mornings", 14, "No phone for the first 30 minutes after waking.",
            check("morning", "Phone-free first 30 minutes")),
        new Stage("Social under 30", 21, "Use your phone's app timer to keep count.",
            check("morning", "Phone-free first 30 minutes"), check("social", "Social media under 30 min")),
        new Stage("Phone-free meals", 25, "Phones away at the table.",
            check("morning", "Phone-free first 30 minutes"), check("social", "Social media under 30 min"),
            check("meal", "One phone-free meal")),
        new Stage("Offline evening", 30, "One hour offline before bed.",
            check("morning", "Phone-free first 30 minutes"), check("social", "Social media under 30 min"),
            check("meal", "One phone-free meal"), check("offline", "Offline hour before bed"))),
    new Program(
        "nature", "Nature & daylight", "health", "🌳", 0xff4f9a5a,
        "Get outside every day, building to half an hour.",
        "People who spent at least 120 minutes a week in nature reported better health and"
            + " well-being than those who spent none.",
        "White et al., Scientific Reports (2019)",
        new Stage("Ten minutes outside", 14, "A park, a garden or a tree-lined street all count.",
            mins("outside", "Time outdoors", 10)),
        new Stage("Morning light", 21, "Get daylight within an hour of waking.",
            mins("outside", "Time outdoors", 15), check("daylight", "Morning daylight")),
        new Stage("Twenty minutes", 25, "Leave the headphones off for part of it.",
            mins("outside", "Time outdoors", 20), check("daylight", "Morning daylight")),
        new Stage("Green half hour", 30, "Notice five things you can see, hear or smell.",
            mins("outside", "Time outdoors", 30), check("daylight", "Morning daylight"))),
    new Program(
        "reader", "Reader's journey", "learn", "📚", 0xffc0703d,
        "From five pages to 30 minutes of reading a day.",
        "In a 12-year study, book readers lived almost two years longer than non-readers, and"
            + " about 30 minutes a day was enough to see the benefit.",
        "Bavishi et al., Social Science & Medicine (2016)",
        new Stage("Five pages", 14, "Keep the book where you'll see it.",
            count("pages", "Read", "pages", 5)),
        new Stage("Ten pages", 21, "Note one idea worth remembering.",
            count("pages", "Read", "pages", 10), check("idea", "Note one idea")),
        new Stage("Twenty minutes", 25, "Read in the same spot each day.",
            mins("read", "Reading time", 20), check("idea", "Note one idea")),
        new Stage("Thirty minutes", 30, "A lifelong reader now.",
            mins("read", "Reading time", 30), check("idea", "Note one idea"))),
    new Program(
        "learn", "Learn anything", "learn", "🧠", 0xffd65a5a,
        "Study smarter with active recall, spacing and teaching it back.",
        "Testing yourself (active recall) and spreading reviews over days beat re-reading for"
            + " long-term memory. Explaining an idea simply shows what you don't know yet.",
        "Roediger & Karpicke, Psychological Science (2006) · Cepeda et al., Psych Bulletin (2006)",
        new Stage("Daily study", 14, "Close the book and write what you remember.",
            mins("study", "Study", 15), check("recall", "Write what I remember")),
        new Stage("Self-test", 21, "Turn notes into questions, then answer them cold.",
            mins("study", "Study", 20), count("quiz", "Quiz myself", "questions", 5)),
        new Stage("Spaced review", 25, "Review yesterday's and last week's material.",
            mins("study", "Study", 25), count("quiz", "Quiz myself", "questions", 10),
            check("review", "Review earlier notes")),
        new Stage("Teach it", 30, "Explain one idea as if to a 12-year-old.",
            mins("study", "Study", 30), count("quiz", "Quiz myself", "questions", 10),
            check("teach", "Explain one idea simply"))),
    new Program(
        "language", "New language", "learn", "🗣️", 0xff2f7fc1,
        "Ten minutes a day, then words, listening and speaking.",
        "Short daily sessions spaced over time build vocabulary that sticks far better than"
            + " occasional long sessions.",
        "Cepeda et al., Psychological Bulletin (2006)",
        new Stage("Ten minutes", 14, "Any app, book or class counts.",
            mins("practice", "Language practice", 10)),
        new Stage("New words", 21, "Say each new word out loud in a sentence.",
            mins("practice", "Language practice", 10), count("words", "New words", "words", 5)),
        new Stage("Listen", 25, "Podcasts, shows or songs in the language.",
            mins("practice", "Language practice", 15), count("words", "New words", "words", 5),
            mins("listen", "Listening", 10)),
        new Stage("Speak", 30, "Talk to yourself, a friend or a tutor.",
            mins("practice", "Language practice", 15), count("words", "New words", "words", 8),
            mins("listen", "Listening", 10), check("speak", "Speak for 3 minutes"))),
    new Program(
        "scripture", "Daily scripture", "learn", "📖", 0xff9a6b3f,
        "A steady time to read, reflect and pray.",
        "Planning exactly when and where you'll do something (an implementation intention) makes"
            + " it far more likely to happen. Writing a short reflection helps you remember it.",
        "Gollwitzer, American Psychologist (1999)",
        new Stage("One chapter", 14, "Same time, same place each day.",
            check("chapter", "Read one chapter")),
        new Stage("Reflect", 21, "Write down one verse or idea to carry with you.",
            check("chapter", "Read one chapter"), check("verse", "Write one verse or insight")),
        new Stage("Quiet time", 25, "Add a few minutes of prayer or stillness.",
            check("chapter", "Read one chapter"), check("verse", "Write one verse or insight"),
            mins("quiet", "Prayer & reflection", 5)),
        new Stage("Deeper study", 30, "Read slowly and study the context.",
            mins("study", "Scripture study", 20), check("verse", "Write one verse or insight"),
            mins("quiet", "Prayer & reflection", 10))),
    new Program(
        "deepwork", "Deep work", "focus", "🎯", 0xff2c3e50,
        "Protect focused time, from one block to a full deep-work morning.",
        "Every switch between tasks costs time to refocus, and brief breaks keep attention from"
            + " fading over long tasks. Focus blocks guard against both.",
        "Mark et al., CHI (2008) · Ariga & Lleras, Cognition (2011)",
        new Stage("One block", 14, "Phone in another room. One task only.",
            check("top3", "Plan my top 3 tasks"), mins("focus", "Focus block", 25)),
        new Stage("Two blocks", 21, "Take a 5-minute break between blocks.",
            check("top3", "Plan my top 3 tasks"), mins("focus", "Focus blocks", 50)),
        new Stage("Three blocks", 25, "Do your hardest task first.",
            check("top3", "Plan my top 3 tasks"), mins("focus", "Focus blocks", 75)),
        new Stage("Deep days", 30, "Close the day with a shutdown ritual.",
            check("top3", "Plan my top 3 tasks"), mins("focus", "Focus blocks", 90),
            check("shutdown", "Shutdown ritual"))),
    new Program(
        "connect", "Connection", "social", "🤝", 0xffd9822b,
        "Strengthen your relationships with small daily touchpoints.",
        "Strong social relationships were linked to a 50% greater chance of survival, an effect"
            + " comparable to quitting smoking.",
        "Holt-Lunstad et al., PLoS Medicine (2010)",
        new Stage("Reach out", 14, "A short message to someone you care about.",
            check("message", "Message someone")),
        new Stage("Real conversation", 21, "Call or talk face to face, no multitasking.",
            check("message", "Message someone"), mins("talk", "Real conversation", 10)),
        new Stage("Show appreciation", 25, "Be specific about what you appreciate.",
            check("message", "Message someone"), mins("talk", "Real conversation", 10),
            check("appreciate", "Appreciate someone")),
        new Stage("Go deeper", 30, "Ask a question you've never asked them.",
            mins("talk", "Real conversation", 15), check("appreciate", "Appreciate someone"),
            check("question", "Ask a meaningful question")))
  };

  static Program program(String id) {
    for (Program p : PROGRAMS) if (p.id.equals(id)) return p;
    return null;
  }

  // ---------------------------------------------------------------- progress

  /** Distinct days on which at least one goal was reached. */
  static int practiceDays(TempoData data) {
    Set<String> days = new HashSet<>();
    for (JSONObject item : data.items()) days.addAll(goalDays(data, item));
    return days.size();
  }

  /** Days on which this activity reached its daily goal. */
  static Set<String> goalDays(TempoData data, JSONObject item) {
    Set<String> days = new TreeSet<>(data.earned(item.optString("id")).keySet());
    for (Map.Entry<String, Integer> e : data.totals(item.optString("id")).entrySet())
      if (e.getValue() >= item.optInt("goal", 1)) days.add(e.getKey());
    return days;
  }

  /** The running plan for a program, or null. */
  static JSONObject planFor(TempoData data, String programId) {
    for (JSONObject p : data.plans()) if (programId.equals(p.optString("program"))) return p;
    return null;
  }

  /** Days on which every step of the current stage was finished, since the stage began. */
  static int stageDays(TempoData data, JSONObject plan) {
    String from = plan.optString("stageStart", today());
    Set<String> together = null;
    JSONArray ids = plan.optJSONArray("steps");
    for (int i = 0; ids != null && i < ids.length(); i++) {
      JSONObject it = data.find(ids.optString(i));
      if (it == null) continue;
      Set<String> d = new HashSet<>();
      for (String day : goalDays(data, it)) if (day.compareTo(from) >= 0) d.add(day);
      if (together == null) together = d;
      else together.retainAll(d);
    }
    return together == null ? 0 : together.size();
  }

  /** {days done in the program so far, total days}. */
  static int[] overall(TempoData data, JSONObject plan, Program p) {
    int stage = plan.optInt("stage"), done = 0;
    for (int i = 0; i < stage && i < p.stages.length; i++) done += p.stages[i].days;
    if (stage < p.stages.length)
      done += plan.optBoolean("complete") || plan.has("pending")
          ? p.stages[stage].days
          : Math.min(p.stages[stage].days, stageDays(data, plan));
    return new int[] {Math.min(done, p.days()), p.days()};
  }

  // ---------------------------------------------------------------- changes

  static String itemId(Program p, Step s) {
    return p.id + "_" + s.key;
  }

  /** Starts a program at its first stage and shows it on Today as a daily routine. */
  static JSONObject start(TempoData data, Program p) {
    JSONObject plan = planFor(data, p.id);
    if (plan != null) return plan;
    plan =
        obj(
            "id", "p" + UUID.randomUUID(), "name", p.name, "steps", new JSONArray(), "daily", true,
            "program", p.id, "started", today());
    data.state.optJSONArray("plans").put(plan);
    applyStage(data, plan, p, 0);
    plan.remove("unlockedOn");
    data.save();
    return plan;
  }

  static void applyStage(TempoData data, JSONObject plan, Program p, int index) {
    Stage stage = p.stages[index];
    JSONArray steps = new JSONArray();
    Set<String> keep = new HashSet<>();
    for (Step s : stage.steps) {
      String id = itemId(p, s);
      keep.add(id);
      JSONObject item = data.find(id);
      if (item == null) {
        item = activity(id, s.name, p.itemCat(), s.mode, s.unit, s.goal);
        data.state.optJSONArray("items").put(item);
      }
      put(item, "name", s.name);
      put(item, "mode", s.mode);
      put(item, "unit", s.unit);
      put(item, "goal", s.goal);
      put(item, "sets", s.sets);
      put(item, "rest", s.rest);
      put(item, "program", p.id);
      if (s.moves != null) put(item, "moves", new JSONArray(Arrays.asList(s.moves)));
      else item.remove("moves");
      item.remove("archived");
      item.remove("graduated");
      // The timer should follow the stage's settings, not old adjustments.
      JSONObject prefs = data.state.optJSONObject("timerPrefs");
      if (prefs != null) prefs.remove(id);
      steps.put(id);
    }
    for (JSONObject item : data.items())
      if (p.id.equals(item.optString("program")) && !keep.contains(item.optString("id")))
        put(item, "archived", true);
    put(plan, "steps", steps);
    put(plan, "stage", index);
    put(plan, "stageStart", today());
    put(plan, "unlockedOn", today());
    plan.remove("pending");
    plan.remove("doneOn");
    plan.remove("cheered");
  }

  /**
   * Moves programs forward: a stage completed on enough days schedules the next stage for
   * tomorrow, and a scheduled stage starts once its day arrives. Returns true if anything changed.
   */
  static boolean sync(TempoData data) {
    boolean changed = false;
    String today = today();
    for (JSONObject plan : data.plans()) {
      Program p = program(plan.optString("program"));
      if (p == null || plan.optBoolean("complete")) continue;
      int stage = Math.min(plan.optInt("stage"), p.stages.length - 1);
      if (plan.has("pending")) {
        if (today.compareTo(plan.optString("pending")) >= 0) {
          applyStage(data, plan, p, stage + 1);
          changed = true;
        }
        continue;
      }
      if (stageDays(data, plan) >= p.stages[stage].days) {
        if (stage + 1 >= p.stages.length) put(plan, "complete", true);
        else put(plan, "pending", offset(today, 1));
        put(plan, "doneOn", today);
        changed = true;
      }
    }
    if (changed) data.save();
    return changed;
  }

  /** A program whose stage was finished today and not yet celebrated; marks it celebrated. */
  static JSONObject cheer(TempoData data) {
    for (JSONObject plan : data.plans())
      if (today().equals(plan.optString("doneOn")) && !plan.optBoolean("cheered")) {
        put(plan, "cheered", true);
        data.save();
        return plan;
      }
    return null;
  }

  /** A program that moved to a new stage today. */
  static JSONObject news(TempoData data) {
    for (JSONObject plan : data.plans())
      if (today().equals(plan.optString("unlockedOn")) && program(plan.optString("program")) != null)
        return plan;
    return null;
  }

  /** Stops a program: removes its routine and hides its activities (history is kept). */
  static void leave(TempoData data, JSONObject plan) {
    String program = plan.optString("program");
    for (JSONObject item : data.items())
      if (!program.isEmpty() && program.equals(item.optString("program"))) put(item, "archived", true);
    JSONArray plans = data.state.optJSONArray("plans");
    for (int i = plans.length() - 1; i >= 0; i--)
      if (plan.optString("id").equals(plans.optJSONObject(i).optString("id"))) plans.remove(i);
    JSONObject run = data.state.optJSONObject("planRun");
    if (run != null && plan.optString("id").equals(run.optString("id"))) data.state.remove("planRun");
  }
}
