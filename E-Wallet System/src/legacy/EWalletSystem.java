import java.util.ArrayList;
import java.util.Scanner;

class User {
    int id;
    String name;
    String email;
    String password;
    double personalWallet;
    ArrayList<String> statement = new ArrayList<>();

    User(String name, String email, String password) {
        this.id = -1;
        this.name = name;
        this.email = email;
        this.password = password;
        this.personalWallet = 0;
        statement.add("Account created for " + name);
    }

    User(int id, String name, String email, String password, double personalWallet) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.password = password;
        this.personalWallet = personalWallet;
        statement.add("Account created for " + name);
    }

    void deposit(double amount) {
        personalWallet += amount;
        statement.add("Deposited to personal wallet: " + amount);
    }

    void deduct(double amount) {
        personalWallet -= amount;
        statement.add("Group savings contribution deducted: " + amount);
    }

    void receive(double amount) {
        personalWallet += amount;
        statement.add("Received merry-go-round payout: " + amount);
    }
}

class GroupSavingAccount {
    String groupName;
    double monthlyContribution;
    double groupBalance;
    int payoutIndex = 0;
    User creator;
    ArrayList<User> members = new ArrayList<>();
    ArrayList<String> groupStatement = new ArrayList<>();

    GroupSavingAccount(String groupName, double monthlyContribution, User creator) {
        this.groupName = groupName;
        this.monthlyContribution = monthlyContribution;
        this.creator = creator;
        this.groupBalance = 0;
        groupStatement.add("Group account created: " + groupName + " by " + creator.name);
    }

    void addMember(User user) {
        if (!members.contains(user)) {
            members.add(user);
            groupStatement.add(user.name + " joined the group.");
            System.out.println(user.name + " joined " + groupName + " successfully.");
        } else {
            System.out.println("You are already a member of this group.");
        }
    }

    boolean isMember(User user) {
        return members.contains(user);
    }

    void collectMonthlySavings() {
        if (members.isEmpty()) {
            System.out.println("No members in the group.");
            return;
        }

        double totalCollected = 0;

        for (User member : members) {
            if (member.personalWallet >= monthlyContribution) {
                member.deduct(monthlyContribution);
                groupBalance += monthlyContribution;
                totalCollected += monthlyContribution;
                groupStatement.add(member.name + " contributed " + monthlyContribution);
            } else {
                groupStatement.add(member.name + " failed to contribute due to low balance.");
            }
        }

        System.out.println("Monthly savings collected: " + totalCollected);
    }

    void merryGoRoundPayout() {
        if (members.isEmpty()) {
            System.out.println("No members available for payout.");
            return;
        }

        if (groupBalance <= 0) {
            System.out.println("Group has no money for payout.");
            return;
        }

        User receiver = members.get(payoutIndex);
        double payoutAmount = groupBalance;

        receiver.receive(payoutAmount);
        groupStatement.add(receiver.name + " received merry-go-round payout of " + payoutAmount);

        System.out.println(receiver.name + " has received payout of " + payoutAmount);

        groupBalance = 0;
        payoutIndex = (payoutIndex + 1) % members.size();
    }

    void viewGroupAccount() {
        System.out.println("\n--- Group Account ---");
        System.out.println("Group Name: " + groupName);
        System.out.println("Created By: " + creator.name);
        System.out.println("Monthly Contribution: " + monthlyContribution);
        System.out.println("Group Balance: " + groupBalance);
        System.out.println("Members: " + members.size());

        if (!members.isEmpty()) {
            System.out.println("Next payout receiver: " + members.get(payoutIndex).name);
        }
    }

    void viewGroupStatement() {
        System.out.println("\n--- Group Statement: " + groupName + " ---");
        for (String record : groupStatement) {
            System.out.println("- " + record);
        }
    }
}

public class EWalletSystem {
    static Scanner input = new Scanner(System.in);
    static ArrayList<User> users = new ArrayList<>();
    static ArrayList<GroupSavingAccount> groupAccounts = new ArrayList<>();

    public static void main(String[] args) {
        int choice;

        do {
            System.out.println("\n===== E-WALLET SYSTEM =====");
            System.out.println("1. Create Account");
            System.out.println("2. Login");
            System.out.println("3. Exit");
            System.out.print("Choose option: ");
            choice = input.nextInt();
            input.nextLine();

            switch (choice) {
                case 1:
                    createAccount();
                    break;
                case 2:
                    User loggedInUser = login();
                    if (loggedInUser != null) {
                        personalWalletMenu(loggedInUser);
                    }
                    break;
                case 3:
                    System.out.println("Thank you for using the E-Wallet System.");
                    break;
                default:
                    System.out.println("Invalid option.");
            }
        } while (choice != 3);
    }

    static void createAccount() {
        System.out.print("Enter name: ");
        String name = input.nextLine();

        System.out.print("Enter email: ");
        String email = input.nextLine();

        if (findUserByEmail(email) != null) {
            System.out.println("Account already exists with this email.");
            return;
        }

        System.out.print("Enter password: ");
        String password = input.nextLine();

        users.add(new User(name, email, password));
        System.out.println("Account created successfully.");
    }

    static User login() {
        System.out.print("Enter email: ");
        String email = input.nextLine();

        System.out.print("Enter password: ");
        String password = input.nextLine();

        User user = findUserByEmail(email);

        if (user != null && user.password.equals(password)) {
            System.out.println("Login successful. Welcome, " + user.name + ".");
            return user;
        }

        System.out.println("Invalid email or password.");
        return null;
    }

    static User findUserByEmail(String email) {
        for (User user : users) {
            if (user.email.equalsIgnoreCase(email)) {
                return user;
            }
        }
        return null;
    }

    static GroupSavingAccount findGroupByName(String groupName) {
        for (GroupSavingAccount group : groupAccounts) {
            if (group.groupName.equalsIgnoreCase(groupName)) {
                return group;
            }
        }
        return null;
    }

    static void personalWalletMenu(User user) {
        int choice;

        do {
            System.out.println("\n===== PERSONAL WALLET =====");
            System.out.println("1. View Account");
            System.out.println("2. Deposit Money");
            System.out.println("3. View Statement");
            System.out.println("4. Create a Group Saving Account");
            System.out.println("5. Join a Group Saving Account");
            System.out.println("6. View My Group Accounts");
            System.out.println("7. View a Group Account");
            System.out.println("8. Collect Fixed Monthly Savings");
            System.out.println("9. Merry-Go-Round Payout");
            System.out.println("10. View Group Statement");
            System.out.println("11. Logout");
            System.out.print("Choose option: ");
            choice = input.nextInt();
            input.nextLine();

            switch (choice) {
                case 1:
                    viewAccount(user);
                    break;
                case 2:
                    depositMoney(user);
                    break;
                case 3:
                    viewStatement(user);
                    break;
                case 4:
                    createGroupSavingAccount(user);
                    break;
                case 5:
                    joinGroupSavingAccount(user);
                    break;
                case 6:
                    viewMyGroupAccounts(user);
                    break;
                case 7:
                    viewSelectedGroupAccount(user);
                    break;
                case 8:
                    collectSelectedGroupSavings(user);
                    break;
                case 9:
                    payoutSelectedGroup(user);
                    break;
                case 10:
                    viewSelectedGroupStatement(user);
                    break;
                case 11:
                    System.out.println("Logged out.");
                    break;
                default:
                    System.out.println("Invalid option.");
            }
        } while (choice != 11);
    }

    static void viewAccount(User user) {
        System.out.println("\n--- Account Details ---");
        System.out.println("Name: " + user.name);
        System.out.println("Email: " + user.email);
        System.out.println("Personal Wallet Balance: " + user.personalWallet);
    }

    static void depositMoney(User user) {
        System.out.print("Enter amount to deposit: ");
        double amount = input.nextDouble();
        input.nextLine();

        if (amount <= 0) {
            System.out.println("Invalid amount.");
            return;
        }

        user.deposit(amount);
        System.out.println("Deposit successful.");
    }

    static void viewStatement(User user) {
        System.out.println("\n--- Personal Statement ---");
        for (String record : user.statement) {
            System.out.println("- " + record);
        }
    }

    static void createGroupSavingAccount(User user) {
        System.out.print("Enter group name: ");
        String groupName = input.nextLine();

        if (findGroupByName(groupName) != null) {
            System.out.println("A group with this name already exists.");
            return;
        }

        System.out.print("Enter fixed monthly contribution: ");
        double contribution = input.nextDouble();
        input.nextLine();

        if (contribution <= 0) {
            System.out.println("Invalid contribution amount.");
            return;
        }

        GroupSavingAccount newGroup = new GroupSavingAccount(groupName, contribution, user);
        newGroup.addMember(user);
        groupAccounts.add(newGroup);

        System.out.println("Group saving account created successfully.");
    }

    static void joinGroupSavingAccount(User user) {
        if (groupAccounts.isEmpty()) {
            System.out.println("No group accounts exist. Create one first.");
            return;
        }

        System.out.print("Enter group name to join: ");
        String groupName = input.nextLine();

        GroupSavingAccount group = findGroupByName(groupName);

        if (group == null) {
            System.out.println("Group not found.");
            return;
        }

        group.addMember(user);
    }

    static void viewMyGroupAccounts(User user) {
        System.out.println("\n--- My Group Accounts ---");
        boolean found = false;

        for (GroupSavingAccount group : groupAccounts) {
            if (group.isMember(user)) {
                System.out.println("- " + group.groupName);
                found = true;
            }
        }

        if (!found) {
            System.out.println("You have not joined any group account.");
        }
    }

    static GroupSavingAccount selectUserGroup(User user) {
        System.out.print("Enter group name: ");
        String groupName = input.nextLine();

        GroupSavingAccount group = findGroupByName(groupName);

        if (group == null) {
            System.out.println("Group not found.");
            return null;
        }

        if (!group.isMember(user)) {
            System.out.println("You are not a member of this group.");
            return null;
        }

        return group;
    }

    static void viewSelectedGroupAccount(User user) {
        GroupSavingAccount group = selectUserGroup(user);

        if (group != null) {
            group.viewGroupAccount();
        }
    }

    static void collectSelectedGroupSavings(User user) {
        GroupSavingAccount group = selectUserGroup(user);

        if (group != null) {
            group.collectMonthlySavings();
        }
    }

    static void payoutSelectedGroup(User user) {
        GroupSavingAccount group = selectUserGroup(user);

        if (group != null) {
            group.merryGoRoundPayout();
        }
    }

    static void viewSelectedGroupStatement(User user) {
        GroupSavingAccount group = selectUserGroup(user);

        if (group != null) {
            group.viewGroupStatement();
        }
    }
}
